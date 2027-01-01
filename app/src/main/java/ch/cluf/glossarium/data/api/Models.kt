package ch.cluf.glossarium.data.api

/** Exercise kind of a quiz question (wire values `qcm` and `typing`). */
enum class ExerciseKind(val wire: String) {
    QCM("qcm"),
    TYPING("typing"),
}

/** Translation direction of a quiz question (wire values `en_fr` and `fr_en`). */
enum class QuestionDirection(val wire: String) {
    EN_FR("en_fr"),
    FR_EN("fr_en"),
}

data class QuestionOption(
    val wordId: Int,
    val text: String,
)

data class QuizQuestion(
    val wordId: Int,
    val exercise: ExerciseKind,
    val direction: QuestionDirection,
    val prompt: String,
    val options: List<QuestionOption>,
    val index: Int,
    val total: Int,
)

data class WrongWord(
    val wordId: Int,
    val sourceText: String,
    val targetText: String,
)

data class SessionSummary(
    val total: Int,
    val firstTryCorrect: Int,
    val wrongWords: List<WrongWord>,
)

/** `POST /sessions` result; `sessionId == null` means there is nothing to do. */
data class SessionStart(
    val sessionId: Int?,
    val question: QuizQuestion?,
)

/** `GET /sessions/{id}` result (also the `openSession` field of `/home`). */
data class SessionState(
    val sessionId: Int,
    val finished: Boolean,
    val question: QuizQuestion?,
    val index: Int,
    val total: Int,
    val summary: SessionSummary?,
)

/** Answer payload sent to `POST /sessions/{id}/answers` (int for QCM, string for typing). */
sealed interface AnswerInput {
    data class Option(val wordId: Int) : AnswerInput
    data class Text(val value: String) : AnswerInput
}

data class AnswerResult(
    val correct: Boolean,
    val expected: String,
    val next: QuizQuestion?,
    val summary: SessionSummary?,
)

data class HomeCurrentLesson(
    val id: Int,
    val title: String,
    val role: String,
    val seen: Int,
    val total: Int,
)

data class HomeTotals(
    val lessons: Int,
    val words: Int,
    val seen: Int,
    val dueToday: Int,
    val mastered: Int,
    val byBox: Map<Int, Int>,
)

data class HomeSummary(
    val dueToday: Int,
    val newAvailable: Int,
    val currentLesson: HomeCurrentLesson?,
    val totals: HomeTotals,
    val openSession: SessionState?,
    val upToDate: Boolean,
)

data class ProgressTotals(
    val total: Int,
    val seen: Int,
    val dueToday: Int,
    val mastered: Int,
    val byBox: Map<Int, Int>,
)

data class LessonProgress(
    val lessonId: Int,
    val title: String,
    val role: String,
    val total: Int,
    val seen: Int,
    val dueToday: Int,
    val mastered: Int,
    val byBox: Map<Int, Int>,
)

data class ProgressSummary(
    val lessons: List<LessonProgress>,
    val totals: ProgressTotals,
)

data class LessonSummary(
    val id: Int,
    val ownerUserId: String,
    val title: String,
    val description: String?,
    val sourceLang: String,
    val targetLang: String,
    val sortOrder: Int,
    val createdAt: String?,
    val updatedAt: String?,
    val role: String,
    val wordCount: Int,
)

data class Word(
    val id: Int,
    val lessonId: Int,
    val sourceText: String,
    val targetText: String,
    val exampleSource: String?,
    val exampleTarget: String?,
    val sortOrder: Int,
    val createdAt: String?,
    val box: Int,
    val dueDate: String?,
    val lastReviewedAt: String?,
    val correctCount: Int,
    val wrongCount: Int,
    val seen: Boolean,
)

data class LessonDetail(
    val lesson: LessonSummary,
    val words: List<Word>,
)
