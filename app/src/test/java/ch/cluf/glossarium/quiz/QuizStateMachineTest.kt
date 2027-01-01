package ch.cluf.glossarium.quiz

import ch.cluf.glossarium.data.api.AnswerInput
import ch.cluf.glossarium.data.api.AnswerResult
import ch.cluf.glossarium.data.api.ApiFailure
import ch.cluf.glossarium.data.api.ExamSummary
import ch.cluf.glossarium.data.api.ExerciseKind
import ch.cluf.glossarium.data.api.QuestionDirection
import ch.cluf.glossarium.data.api.QuizQuestion
import ch.cluf.glossarium.data.api.SessionStart
import ch.cluf.glossarium.data.api.SessionState
import ch.cluf.glossarium.data.api.SessionSummary
import ch.cluf.glossarium.data.api.WrongWord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuizStateMachineTest {

    private fun question(
        wordId: Int,
        index: Int = 1,
        total: Int = 5,
        exercise: ExerciseKind = ExerciseKind.QCM,
    ) = QuizQuestion(
        wordId = wordId,
        exercise = exercise,
        direction = if (exercise == ExerciseKind.QCM) QuestionDirection.EN_FR else QuestionDirection.FR_EN,
        prompt = "prompt-$wordId",
        options = emptyList(),
        index = index,
        total = total,
    )

    private fun summary(
        total: Int = 3,
        firstTryCorrect: Int = 2,
        wrongWords: List<WrongWord> = listOf(WrongWord(12, "dog", "chien")),
    ) = SessionSummary(total, firstTryCorrect, wrongWords)

    private fun started(machine: QuizStateMachine, first: QuizQuestion = question(1)) {
        machine.startLoading()
        machine.sessionStarted(SessionStart(10, first))
    }

    @Test
    fun `initial state is idle and start loading moves to loading`() {
        val machine = QuizStateMachine()
        assertEquals(QuizState.Idle, machine.state)
        machine.startLoading()
        assertEquals(QuizState.Loading, machine.state)
    }

    @Test
    fun `session start shows the first question`() {
        val machine = QuizStateMachine()
        started(machine)
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
    }

    @Test
    fun `session start with null session id means nothing to do`() {
        val machine = QuizStateMachine()
        machine.startLoading()
        machine.sessionStarted(SessionStart(null, null))
        assertEquals(QuizState.Empty, machine.state)
        machine.startLoading()
        machine.sessionStarted(SessionStart(10, null))
        assertEquals(QuizState.Empty, machine.state)
    }

    @Test
    fun `session start failure shows an error`() {
        val machine = QuizStateMachine()
        machine.startLoading()
        machine.sessionStartFailed(ApiFailure.Offline)
        assertEquals(QuizState.Error(ApiFailure.Offline), machine.state)
    }

    @Test
    fun `session start failure is ignored outside loading`() {
        val machine = QuizStateMachine()
        machine.sessionStartFailed(ApiFailure.Offline)
        assertEquals(QuizState.Idle, machine.state)
    }

    @Test
    fun `question to submitting to feedback to next question`() {
        val machine = QuizStateMachine()
        started(machine)

        assertTrue(machine.submit(AnswerInput.Option(101)))
        assertEquals(
            QuizState.Submitting(10, question(1), AnswerInput.Option(101), isRetry = false),
            machine.state,
        )

        machine.answerSucceeded(
            AnswerResult(
                correct = true,
                expected = "chat",
                next = question(2, index = 2),
                summary = null,
            ),
        )
        val feedback = machine.state as QuizState.Feedback
        assertEquals(10, feedback.sessionId)
        assertEquals(question(1), feedback.question)
        assertEquals(AnswerInput.Option(101), feedback.answer)
        assertFalse(feedback.isRetry)
        assertTrue(feedback.correct)
        assertEquals("chat", feedback.expected)
        assertEquals(question(2, index = 2), feedback.next)
        assertEquals(null, feedback.summary)

        assertTrue(machine.next())
        assertEquals(QuizState.Question(10, question(2, index = 2), isRetry = false), machine.state)
    }

    @Test
    fun `typing answer is kept through submitting and feedback`() {
        val machine = QuizStateMachine()
        val typing = question(2, index = 2, exercise = ExerciseKind.TYPING)
        started(machine, typing)

        assertTrue(machine.submit(AnswerInput.Text("dog")))
        assertEquals(
            QuizState.Submitting(10, typing, AnswerInput.Text("dog"), isRetry = false),
            machine.state,
        )

        machine.answerSucceeded(
            AnswerResult(correct = false, expected = "dog", next = question(3, index = 3), summary = null),
        )
        val feedback = machine.state as QuizState.Feedback
        assertEquals(AnswerInput.Text("dog"), feedback.answer)
        assertFalse(feedback.correct)
        assertEquals("dog", feedback.expected)
    }

    @Test
    fun `a later question for an already answered word is a retry`() {
        val machine = QuizStateMachine()
        started(machine, question(1, index = 1, total = 3))

        assertTrue(machine.submit(AnswerInput.Option(11)))
        machine.answerSucceeded(
            AnswerResult(correct = false, expected = "chat", next = question(2, index = 2, total = 3), summary = null),
        )
        assertTrue(machine.next())
        assertEquals(QuizState.Question(10, question(2, index = 2, total = 3), isRetry = false), machine.state)

        assertTrue(machine.submit(AnswerInput.Option(21)))
        machine.answerSucceeded(
            AnswerResult(correct = true, expected = "chien", next = question(1, index = 3, total = 3), summary = null),
        )
        assertTrue(machine.next())

        assertEquals(QuizState.Question(10, question(1, index = 3, total = 3), isRetry = true), machine.state)

        assertTrue(machine.submit(AnswerInput.Option(11)))
        machine.answerSucceeded(
            AnswerResult(correct = true, expected = "chat", next = null, summary = summary()),
        )
        assertTrue((machine.state as QuizState.Feedback).isRetry)
        assertTrue(machine.next())
        assertEquals(QuizState.Summary(summary()), machine.state)
    }

    @Test
    fun `end of session with summary goes to the summary`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerSucceeded(
            AnswerResult(correct = false, expected = "chat", next = null, summary = summary()),
        )
        assertTrue(machine.next())
        assertEquals(QuizState.Summary(summary()), machine.state)
    }

    @Test
    fun `next null without summary gives an empty summary`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerSucceeded(
            AnswerResult(correct = true, expected = "chat", next = null, summary = null),
        )
        assertTrue(machine.next())
        assertEquals(QuizState.Summary(null), machine.state)
    }

    @Test
    fun `next is only accepted from feedback`() {
        val machine = QuizStateMachine()
        assertFalse(machine.next())
        started(machine)
        assertFalse(machine.next())
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
    }

    @Test
    fun `submit is only accepted from a question`() {
        val machine = QuizStateMachine()
        assertFalse(machine.submit(AnswerInput.Option(1)))
        assertEquals(QuizState.Idle, machine.state)

        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        assertFalse(machine.submit(AnswerInput.Option(102)))
        assertEquals(
            QuizState.Submitting(10, question(1), AnswerInput.Option(101), isRetry = false),
            machine.state,
        )
    }

    @Test
    fun `answer callbacks are ignored outside submitting`() {
        val machine = QuizStateMachine()
        started(machine)
        machine.answerSucceeded(AnswerResult(true, "chat", null, null))
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
        machine.answerFailed(ApiFailure.Offline)
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
    }

    @Test
    fun `failed answer keeps the question and answer then resyncs to the same question`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerFailed(ApiFailure.Offline)

        val failed = machine.state as QuizState.AnswerFailed
        assertEquals(10, failed.sessionId)
        assertEquals(question(1), failed.question)
        assertEquals(AnswerInput.Option(101), failed.answer)
        assertFalse(failed.isRetry)
        assertEquals(ApiFailure.Offline, failed.failure)

        // Not a feedback: the answer was never confirmed by the server.
        assertFalse(machine.next())

        assertTrue(machine.beginResync())
        assertEquals(
            QuizState.Resyncing(10, question(1), AnswerInput.Option(101), isRetry = false),
            machine.state,
        )

        machine.resynced(
            SessionState(
                sessionId = 10,
                finished = false,
                question = question(1),
                index = 1,
                total = 5,
                summary = null,
            ),
        )
        // Back to the same question without feedback; the failed attempt is not counted.
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)

        // The user can answer again once the server state is confirmed.
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerSucceeded(
            AnswerResult(correct = true, expected = "chat", next = question(2, index = 2), summary = null),
        )
        assertTrue((machine.state as QuizState.Feedback).correct)
    }

    @Test
    fun `resync adopts the server next question when the answer was recorded`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerFailed(ApiFailure.Server)
        assertTrue(machine.beginResync())

        machine.resynced(
            SessionState(
                sessionId = 10,
                finished = false,
                question = question(2, index = 2),
                index = 2,
                total = 5,
                summary = null,
            ),
        )
        // No feedback banner (skipped), no replay, straight to the server's current question.
        assertEquals(QuizState.Question(10, question(2, index = 2), isRetry = false), machine.state)
    }

    @Test
    fun `resync shows the summary when the session finished server-side`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerFailed(ApiFailure.Offline)
        assertTrue(machine.beginResync())

        machine.resynced(
            SessionState(
                sessionId = 10,
                finished = true,
                question = null,
                index = 5,
                total = 5,
                summary = summary(),
            ),
        )
        assertEquals(QuizState.Summary(summary()), machine.state)
    }

    @Test
    fun `resync failure goes back to the failed answer state with the new failure`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Text("cat")))
        machine.answerFailed(ApiFailure.Server)
        assertTrue(machine.beginResync())
        machine.resyncFailed(ApiFailure.Offline)

        assertEquals(
            QuizState.AnswerFailed(10, question(1), AnswerInput.Text("cat"), isRetry = false, failure = ApiFailure.Offline),
            machine.state,
        )
    }

    @Test
    fun `resync transitions are only accepted from the failed answer state`() {
        val machine = QuizStateMachine()
        assertFalse(machine.beginResync())
        started(machine)
        assertFalse(machine.beginResync())

        val state = SessionState(10, false, question(2, index = 2), 2, 5, null)
        machine.resynced(state)
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
        machine.resyncFailed(ApiFailure.Offline)
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
    }

    @Test
    fun `resync with no question and no summary yields empty`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerFailed(ApiFailure.Offline)
        assertTrue(machine.beginResync())
        machine.resynced(
            SessionState(sessionId = 10, finished = false, question = null, index = 1, total = 1, summary = null),
        )
        assertEquals(QuizState.Empty, machine.state)
    }

    @Test
    fun `resync finished without summary yields a null summary`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerFailed(ApiFailure.Offline)
        assertTrue(machine.beginResync())
        machine.resynced(
            SessionState(sessionId = 10, finished = true, question = null, index = 1, total = 1, summary = null),
        )
        assertEquals(QuizState.Summary(null), machine.state)
    }

    @Test
    fun `abandon resets the machine and clears retry tracking`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerSucceeded(AnswerResult(true, "chat", question(1, index = 2), null))
        assertTrue(machine.next())
        assertTrue((machine.state as QuizState.Question).isRetry)

        machine.reset()
        assertEquals(QuizState.Idle, machine.state)
        assertFalse(machine.next())

        started(machine, question(1, index = 1, total = 2))
        assertEquals(QuizState.Question(10, question(1, index = 1, total = 2), isRetry = false), machine.state)
    }

    @Test
    fun `a new loading round resets the retry tracking`() {
        val machine = QuizStateMachine()
        started(machine)
        assertTrue(machine.submit(AnswerInput.Option(101)))
        machine.answerSucceeded(AnswerResult(true, "chat", null, null))

        started(machine)
        assertEquals(QuizState.Question(10, question(1), isRetry = false), machine.state)
    }

    private fun examQuestion(
        wordId: Int,
        index: Int = 1,
        total: Int = 2,
    ) = question(wordId, index = index, total = total, exercise = ExerciseKind.DICTATION)
        .copy(spokenText = "chair-$wordId")

    private val passedExamSummary = SessionSummary(
        total = 2,
        firstTryCorrect = 2,
        wrongWords = emptyList(),
        xpGained = 70,
        gamification = null,
        exam = ExamSummary(
            lessonId = 3,
            lessonTitle = "Animals",
            percent = 100,
            required = 2,
            passPercent = 80,
            passed = true,
            alreadyValidated = false,
        ),
    )

    @Test
    fun `exam session starts a dictation question and never marks a retry`() {
        val machine = QuizStateMachine()
        machine.startLoading(QuizMode.EXAM)
        assertEquals(QuizState.Loading, machine.state)
        val first = examQuestion(1, index = 1)
        machine.sessionStarted(SessionStart(20, first))
        assertEquals(QuizState.Question(20, first, isRetry = false), machine.state)

        assertTrue(machine.submit(AnswerInput.Text("chair")))
        machine.answerSucceeded(
            AnswerResult(
                correct = true,
                expected = "chair",
                next = examQuestion(1, index = 2),
                summary = null,
            ),
        )
        val feedback = machine.state as QuizState.Feedback
        assertTrue(feedback.correct)
        assertFalse(feedback.isRetry)
        assertEquals(ExerciseKind.DICTATION, feedback.question.exercise)
        assertTrue(machine.next())
        // Even a repeated word id stays a plain question in an exam: no retry badge.
        assertEquals(
            QuizState.Question(20, examQuestion(1, index = 2), isRetry = false),
            machine.state,
        )
    }

    @Test
    fun `exam ends on its summary with the exam block`() {
        val machine = QuizStateMachine()
        machine.startLoading(QuizMode.EXAM)
        val first = examQuestion(1, index = 1)
        machine.sessionStarted(SessionStart(20, first))
        assertTrue(machine.submit(AnswerInput.Text("chair")))
        machine.answerSucceeded(
            AnswerResult(
                correct = true,
                expected = "chair",
                next = null,
                summary = passedExamSummary,
            ),
        )
        assertTrue(machine.next())
        assertEquals(QuizState.Summary(passedExamSummary), machine.state)
        val exam = (machine.state as QuizState.Summary).summary!!.exam!!
        assertTrue(exam.passed)
        assertEquals(3, exam.lessonId)
        assertEquals(100, exam.percent)
    }

    @Test
    fun `exam failed summary keeps the retry-tomorrow exam fields`() {
        val failed = SessionSummary(
            total = 5,
            firstTryCorrect = 3,
            wrongWords = listOf(WrongWord(12, "chair", "la chaise")),
            xpGained = 30,
            exam = ExamSummary(
                lessonId = 3,
                lessonTitle = "Animals",
                percent = 60,
                required = 4,
                passPercent = 80,
                passed = false,
                alreadyValidated = false,
            ),
        )
        val machine = QuizStateMachine()
        machine.startLoading(QuizMode.EXAM)
        machine.sessionStarted(SessionStart(20, examQuestion(1, index = 5, total = 5)))
        assertTrue(machine.submit(AnswerInput.Text("chair")))
        machine.answerSucceeded(AnswerResult(false, "chair", null, failed))
        assertTrue(machine.next())
        val summary = (machine.state as QuizState.Summary).summary!!
        assertFalse(summary.exam!!.passed)
        assertEquals(4, summary.exam.required)
        assertEquals(80, summary.exam.passPercent)
        assertEquals(1, summary.wrongWords.size)
    }

    @Test
    fun `exam answer failure resyncs to the server state without retry`() {
        val machine = QuizStateMachine()
        machine.startLoading(QuizMode.EXAM)
        val first = examQuestion(1, index = 1)
        machine.sessionStarted(SessionStart(20, first))
        assertTrue(machine.submit(AnswerInput.Text("chair")))
        machine.answerFailed(ApiFailure.Offline)
        assertTrue(machine.beginResync())
        machine.resynced(
            SessionState(
                sessionId = 20,
                finished = false,
                question = examQuestion(1, index = 2),
                index = 2,
                total = 2,
                summary = null,
                kind = "exam",
                lessonId = 3,
                lessonTitle = "Animals",
            ),
        )
        assertEquals(
            QuizState.Question(20, examQuestion(1, index = 2), isRetry = false),
            machine.state,
        )
    }

    @Test
    fun `exam resync to a finished session shows the exam summary`() {
        val machine = QuizStateMachine()
        machine.startLoading(QuizMode.EXAM)
        machine.sessionStarted(SessionStart(20, examQuestion(1, index = 2)))
        assertTrue(machine.submit(AnswerInput.Text("chair")))
        machine.answerFailed(ApiFailure.Server)
        assertTrue(machine.beginResync())
        machine.resynced(
            SessionState(
                sessionId = 20,
                finished = true,
                question = null,
                index = 2,
                total = 2,
                summary = passedExamSummary,
                kind = "exam",
                lessonId = 3,
                lessonTitle = "Animals",
            ),
        )
        assertEquals(QuizState.Summary(passedExamSummary), machine.state)
    }
}
