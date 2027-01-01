package ch.cluf.glossarium.data.api

/** Exercise kind of a quiz question (wire values `qcm`, `typing`, `dictation`). */
enum class ExerciseKind(val wire: String) {
    QCM("qcm"),
    TYPING("typing"),
    DICTATION("dictation"),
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
    /** English word read by TTS in a `dictation` question; never displayed. */
    val spokenText: String? = null,
)

data class WrongWord(
    val wordId: Int,
    val sourceText: String,
    val targetText: String,
)

data class ExamSummary(
    val lessonId: Int?,
    val lessonTitle: String?,
    val percent: Int,
    val required: Int,
    val passPercent: Int,
    val passed: Boolean,
    val alreadyValidated: Boolean,
)

data class GamificationBadge(
    val id: String,
    val title: String,
    val emoji: String,
    val unlocked: Boolean,
)

data class Gamification(
    val xp: Int,
    val level: Int,
    val levelName: String,
    val levelMinXp: Int,
    val nextLevelXp: Int?,
    val streak: Int,
    val bestStreak: Int,
    val daysActive: Int,
    val sessionsFinished: Int,
    val lessonsValidated: Int,
    val badges: List<GamificationBadge>,
)

data class SessionSummary(
    val total: Int,
    val firstTryCorrect: Int,
    val wrongWords: List<WrongWord>,
    val xpGained: Int? = null,
    val gamification: Gamification? = null,
    val exam: ExamSummary? = null,
)

/** Goal of an exam attempt (`{passPercent, required, total}`). */
data class ExamGoal(
    val passPercent: Int,
    val required: Int,
    val total: Int,
)

/** `POST /lessons/{id}/exam` result (new attempt or resumed open one). */
data class ExamStart(
    val sessionId: Int?,
    val lessonId: Int,
    val lessonTitle: String,
    val question: QuizQuestion?,
    val exam: ExamGoal?,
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
    /** Optional exam fields (absent on server 0.1.x and daily sessions). */
    val kind: String? = null,
    val lessonId: Int? = null,
    val lessonTitle: String? = null,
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

/** First unlocked, unvalidated lesson whose exam can be taken (`/home.examReady`). */
data class ExamReady(
    val lessonId: Int,
    val title: String,
    val open: Boolean,
)

/**
 * Exam gate of `/home.gate` (server 1.1.0): the lesson waiting for its exam,
 * which locks the next lesson of the same language pair until it is passed.
 */
data class HomeGate(
    val lessonId: Int,
    val title: String,
    val open: Boolean,
    val canRetry: Boolean,
    val retryFrom: String?,
)

data class HomeSummary(
    val dueToday: Int,
    val newAvailable: Int,
    val currentLesson: HomeCurrentLesson?,
    val totals: HomeTotals,
    val openSession: SessionState?,
    val upToDate: Boolean,
    val examReady: ExamReady? = null,
    val gamification: Gamification? = null,
    val gate: HomeGate? = null,
)

data class ProgressTotals(
    val total: Int,
    val seen: Int,
    val dueToday: Int,
    val mastered: Int,
    val byBox: Map<Int, Int>,
)

/** Derived exam status of a lesson (`/progress.lessons[].exam`). */
data class LessonExam(
    val unlocked: Boolean,
    val open: Boolean,
    val validated: Boolean,
    val validatedAt: String?,
    val attempts: Int,
    val lastPercent: Int?,
    val lastAttemptAt: String?,
    val bestPercent: Int?,
    val canRetry: Boolean,
    val retryFrom: String?,
    val required: Int,
    val passPercent: Int,
    /** True while an earlier lesson of the same language pair is not validated (server 1.1.0). */
    val locked: Boolean = false,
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
    val exam: LessonExam? = null,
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
