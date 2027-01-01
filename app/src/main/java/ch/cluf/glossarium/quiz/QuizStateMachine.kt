package ch.cluf.glossarium.quiz

import ch.cluf.glossarium.data.api.AnswerInput
import ch.cluf.glossarium.data.api.AnswerResult
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.QuizQuestion
import ch.cluf.glossarium.data.api.SessionStart
import ch.cluf.glossarium.data.api.SessionState
import ch.cluf.glossarium.data.api.SessionSummary

/** Daily session or lesson exam (same server loop, no retry inside an exam). */
enum class QuizMode {
    DAILY,
    EXAM,
}

/**
 * States of the quiz loop. The session queue lives server-side: this is only
 * the local "question -> answer -> feedback -> next" view, plus the non-idempotent
 * answer failure path (retry = resync `GET /sessions/{id}`, never blind replay).
 */
sealed interface QuizState {
    /** Nothing started yet (initial state or after leaving the quiz). */
    data object Idle : QuizState

    /** `POST /sessions` in flight. */
    data object Loading : QuizState

    /** `sessionId == null`: there is nothing to review or learn right now. */
    data object Empty : QuizState

    /** `POST /sessions` failed; the user can retry. */
    data class Error(val failure: ApiFailure) : QuizState

    /** A question is displayed and waits for the user's answer. */
    data class Question(
        val sessionId: Int,
        val question: QuizQuestion,
        val isRetry: Boolean,
    ) : QuizState

    /** `POST /sessions/{id}/answers` in flight for [answer]. */
    data class Submitting(
        val sessionId: Int,
        val question: QuizQuestion,
        val answer: AnswerInput,
        val isRetry: Boolean,
    ) : QuizState

    /**
     * The answer POST failed (offline, server or 400). The question and the
     * user's answer are kept; retrying must resync `GET /sessions/{id}` first.
     */
    data class AnswerFailed(
        val sessionId: Int,
        val question: QuizQuestion,
        val answer: AnswerInput,
        val isRetry: Boolean,
        val failure: ApiFailure,
    ) : QuizState

    /** `GET /sessions/{id}` resync in flight after a failed answer. */
    data class Resyncing(
        val sessionId: Int,
        val question: QuizQuestion,
        val answer: AnswerInput,
        val isRetry: Boolean,
    ) : QuizState

    /** Server graded the answer; shows green/red feedback and waits for "Suivant". */
    data class Feedback(
        val sessionId: Int,
        val question: QuizQuestion,
        val answer: AnswerInput,
        val isRetry: Boolean,
        val correct: Boolean,
        val expected: String,
        val next: QuizQuestion?,
        val summary: SessionSummary?,
    ) : QuizState

    /** End of the session (summary is null only when the server did not send one). */
    data class Summary(val summary: SessionSummary?) : QuizState
}

/**
 * Pure quiz state machine (no Android, no network): every UI transition is a
 * plain method returning a new immutable [QuizState], unit-tested on the JVM.
 */
class QuizStateMachine {
    var state: QuizState = QuizState.Idle
        private set

    private var mode: QuizMode = QuizMode.DAILY

    /** Words already answered successfully in this daily session: a later question for one is a retry. */
    private val answeredWordIds = mutableSetOf<Int>()

    /** Abandons the quiz and clears the retry tracking (next visit starts clean). */
    fun reset() {
        state = QuizState.Idle
        mode = QuizMode.DAILY
        answeredWordIds.clear()
    }

    fun startLoading(mode: QuizMode = QuizMode.DAILY) {
        this.mode = mode
        answeredWordIds.clear()
        state = QuizState.Loading
    }

    fun sessionStartFailed(failure: ApiFailure) {
        if (state !is QuizState.Loading) return
        state = QuizState.Error(failure)
    }

    fun sessionStarted(start: SessionStart) {
        if (state !is QuizState.Loading) return
        val id = start.sessionId
        val question = start.question
        state = if (id == null || question == null) {
            QuizState.Empty
        } else {
            QuizState.Question(id, question, isRetry = isRetryCandidate(question.wordId))
        }
    }

    /** Inside an exam a word is never a retry: each word is asked once and only the first answer counts. */
    private fun isRetryCandidate(wordId: Int): Boolean =
        mode == QuizMode.DAILY && wordId in answeredWordIds

    /** Records the user's answer and moves to [QuizState.Submitting]; false when not asking. */
    fun submit(answer: AnswerInput): Boolean {
        val current = state as? QuizState.Question ?: return false
        state = QuizState.Submitting(current.sessionId, current.question, answer, current.isRetry)
        return true
    }

    fun answerSucceeded(result: AnswerResult) {
        val submitting = state as? QuizState.Submitting ?: return
        if (mode == QuizMode.DAILY) {
            answeredWordIds.add(submitting.question.wordId)
        }
        state = QuizState.Feedback(
            sessionId = submitting.sessionId,
            question = submitting.question,
            answer = submitting.answer,
            isRetry = submitting.isRetry,
            correct = result.correct,
            expected = result.expected,
            next = result.next,
            summary = result.summary,
        )
    }

    fun answerFailed(failure: ApiFailure) {
        val submitting = state as? QuizState.Submitting ?: return
        state = QuizState.AnswerFailed(
            sessionId = submitting.sessionId,
            question = submitting.question,
            answer = submitting.answer,
            isRetry = submitting.isRetry,
            failure = failure,
        )
    }

    /** Retrying a failed answer starts with a resync, never a blind replay. */
    fun beginResync(): Boolean {
        val failed = state as? QuizState.AnswerFailed ?: return false
        state = QuizState.Resyncing(
            sessionId = failed.sessionId,
            question = failed.question,
            answer = failed.answer,
            isRetry = failed.isRetry,
        )
        return true
    }

    fun resyncFailed(failure: ApiFailure) {
        val resyncing = state as? QuizState.Resyncing ?: return
        state = QuizState.AnswerFailed(
            sessionId = resyncing.sessionId,
            question = resyncing.question,
            answer = resyncing.answer,
            isRetry = resyncing.isRetry,
            failure = failure,
        )
    }

    /**
     * Adopts the server's current state after the resync: the recorded answer
     * is never replayed, and the current server question is shown without
     * feedback (a skipped feedback banner at worst, never a double count).
     */
    fun resynced(session: SessionState) {
        if (state !is QuizState.Resyncing) return
        val question = session.question
        state = when {
            session.finished -> QuizState.Summary(session.summary)
            question != null -> QuizState.Question(
                sessionId = session.sessionId,
                question = question,
                isRetry = isRetryCandidate(question.wordId),
            )
            session.summary != null -> QuizState.Summary(session.summary)
            else -> QuizState.Empty
        }
    }

    /** Moves from feedback to the next question or the summary; false when not in feedback. */
    fun next(): Boolean {
        val feedback = state as? QuizState.Feedback ?: return false
        state = when {
            feedback.summary != null -> QuizState.Summary(feedback.summary)
            feedback.next != null -> QuizState.Question(
                sessionId = feedback.sessionId,
                question = feedback.next,
                isRetry = isRetryCandidate(feedback.next.wordId),
            )
            else -> QuizState.Summary(null)
        }
        return true
    }
}
