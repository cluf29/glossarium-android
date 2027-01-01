package ch.cluf.glossarium.data.api

/**
 * Typed client of the Nextcloud `glossarium` app API (`/api/v1`). Student
 * paths only: read-home/progress/lessons plus the session and exam POSTs.
 *
 * Every call throws [ApiFailureException] (or an IO error mapped with
 * [ApiFailure.fromException]) on failure; no secret is ever part of a failure.
 */
interface GlossariumApi {
    suspend fun getHome(): HomeSummary
    suspend fun getProgress(): ProgressSummary
    suspend fun getLessons(): List<LessonSummary>
    suspend fun getLesson(id: Int): LessonDetail
    suspend fun createSession(): SessionStart
    suspend fun createExam(lessonId: Int): ExamStart
    suspend fun getSession(id: Int): SessionState
    suspend fun submitAnswer(sessionId: Int, wordId: Int, answer: AnswerInput): AnswerResult
}
