package ch.cluf.glossarium.quiz

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.data.api.AnswerInput
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.GlossariumApi
import ch.cluf.glossarium.data.api.Word
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Thin ViewModel around the pure [QuizStateMachine]: runs the blocking API
 * calls from [GlossariumApi] in [viewModelScope] and survives a rotation
 * without losing the current question or feedback. The session itself lives
 * server-side, so process death simply restarts via `POST /sessions` (resume).
 */
class QuizViewModel(private val container: AppContainer) : ViewModel() {
    private val machine = QuizStateMachine()

    var state by mutableStateOf(machine.state)
        private set

    /** Bumped when the in-memory library finishes loading (example/English word). */
    var libraryRevision by mutableIntStateOf(0)
        private set

    private fun publish() {
        state = machine.state
    }

    /** Starts the quiz on first entry; no-op while a question/feedback is in progress. */
    fun startIfNeeded() {
        if (state == QuizState.Idle) start()
    }

    /** Starts (or retries starting) a session: `POST /sessions` is idempotent. */
    fun start() {
        val api = container.clientOrNull()
        if (api == null) {
            machine.startLoading()
            machine.sessionStartFailed(ApiFailure.Unauthorized)
            publish()
            return
        }
        machine.startLoading()
        publish()
        viewModelScope.launch {
            try {
                val start = api.createSession()
                machine.sessionStarted(start)
                publish()
                if (start.question != null) loadLibrary(api)
            } catch (c: CancellationException) {
                throw c
            } catch (e: Throwable) {
                machine.sessionStartFailed(ApiFailure.fromException(e))
                publish()
            }
        }
    }

    private fun loadLibrary(api: GlossariumApi) {
        viewModelScope.launch {
            try {
                container.library.ensureLoaded(api)
                libraryRevision++
            } catch (c: CancellationException) {
                throw c
            } catch (_: Throwable) {
                // Examples are a bonus: the quiz keeps working without them.
            }
        }
    }

    /** Submits the answer to the current question (QCM option or typed text). */
    fun submit(answer: AnswerInput) {
        if (!machine.submit(answer)) return
        publish()
        val submitting = state as? QuizState.Submitting ?: return
        val api = container.clientOrNull()
        if (api == null) {
            machine.answerFailed(ApiFailure.Unauthorized)
            publish()
            return
        }
        viewModelScope.launch {
            try {
                val result = api.submitAnswer(
                    sessionId = submitting.sessionId,
                    wordId = submitting.question.wordId,
                    answer = submitting.answer,
                )
                machine.answerSucceeded(result)
                publish()
            } catch (c: CancellationException) {
                throw c
            } catch (e: Throwable) {
                machine.answerFailed(ApiFailure.fromException(e))
                publish()
            }
        }
    }

    /**
     * After a failed answer: resyncs the server state with `GET /sessions/{id}`
     * instead of replaying the answer (the answer POST is not idempotent).
     */
    fun retryAfterFailure() {
        if (!machine.beginResync()) return
        publish()
        val resyncing = state as? QuizState.Resyncing ?: return
        val api = container.clientOrNull()
        if (api == null) {
            machine.resyncFailed(ApiFailure.Unauthorized)
            publish()
            return
        }
        viewModelScope.launch {
            try {
                val session = api.getSession(resyncing.sessionId)
                machine.resynced(session)
                publish()
            } catch (c: CancellationException) {
                throw c
            } catch (e: Throwable) {
                machine.resyncFailed(ApiFailure.fromException(e))
                publish()
            }
        }
    }

    fun next() {
        if (machine.next()) publish()
    }

    /** Leaves the quiz: the server keeps the open session, this visit is discarded. */
    fun leave() {
        machine.reset()
        publish()
    }

    fun word(wordId: Int): Word? = container.library.word(wordId)
}
