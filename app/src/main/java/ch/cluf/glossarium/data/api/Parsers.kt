package ch.cluf.glossarium.data.api

import org.json.JSONArray
import org.json.JSONObject

/**
 * Pure parsers from the Glossarium API JSON bodies to the API models (org.json,
 * no Android dependency). Any shape mismatch raises [ApiFailure.Malformed] so
 * the UI never shows a half-parsed response.
 */
object ApiParsers {

    fun parseHome(body: String): HomeSummary {
        val json = parseObject(body)
        return HomeSummary(
            dueToday = json.reqInt("dueToday"),
            newAvailable = json.reqInt("newAvailable"),
            currentLesson = json.nullableObject("currentLesson")?.let(::parseCurrentLesson),
            totals = parseHomeTotals(json.reqObject("totals")),
            openSession = json.nullableObject("openSession")?.let(::parseSessionState),
            upToDate = json.reqBool("upToDate"),
        )
    }

    fun parseProgress(body: String): ProgressSummary {
        val json = parseObject(body)
        val lessons = json.reqArray("lessons").objects().map(::parseLessonProgress)
        val totals = parseProgressTotals(json.reqObject("totals"))
        return ProgressSummary(lessons = lessons, totals = totals)
    }

    fun parseLessons(body: String): List<LessonSummary> =
        parseArray(body).objects().map(::parseLessonSummary)

    fun parseLessonDetail(body: String): LessonDetail {
        val json = parseObject(body)
        return LessonDetail(
            lesson = parseLessonSummary(json),
            words = json.reqArray("words").objects().map(::parseWord),
        )
    }

    fun parseSessionStart(body: String): SessionStart {
        val json = parseObject(body)
        return SessionStart(
            sessionId = json.nullableInt("sessionId"),
            question = json.nullableObject("question")?.let(::parseQuestion),
        )
    }

    fun parseSessionState(body: String): SessionState = parseSessionState(parseObject(body))

    fun parseAnswerResult(body: String): AnswerResult {
        val json = parseObject(body)
        return AnswerResult(
            correct = json.reqBool("correct"),
            expected = json.reqString("expected"),
            next = json.nullableObject("next")?.let(::parseQuestion),
            summary = json.nullableObject("summary")?.let(::parseSummary),
        )
    }

    private fun parseCurrentLesson(json: JSONObject): HomeCurrentLesson = HomeCurrentLesson(
        id = json.reqInt("id"),
        title = json.reqString("title"),
        role = json.reqString("role"),
        seen = json.reqInt("seen"),
        total = json.reqInt("total"),
    )

    private fun parseHomeTotals(json: JSONObject): HomeTotals = HomeTotals(
        lessons = json.reqInt("lessons"),
        words = json.reqInt("words"),
        seen = json.reqInt("seen"),
        dueToday = json.reqInt("dueToday"),
        mastered = json.reqInt("mastered"),
        byBox = parseByBox(json.reqObject("byBox")),
    )

    private fun parseProgressTotals(json: JSONObject): ProgressTotals = ProgressTotals(
        total = json.reqInt("total"),
        seen = json.reqInt("seen"),
        dueToday = json.reqInt("dueToday"),
        mastered = json.reqInt("mastered"),
        byBox = parseByBox(json.reqObject("byBox")),
    )

    private fun parseLessonProgress(json: JSONObject): LessonProgress = LessonProgress(
        lessonId = json.reqInt("lessonId"),
        title = json.reqString("title"),
        role = json.reqString("role"),
        total = json.reqInt("total"),
        seen = json.reqInt("seen"),
        dueToday = json.reqInt("dueToday"),
        mastered = json.reqInt("mastered"),
        byBox = parseByBox(json.reqObject("byBox")),
    )

    private fun parseLessonSummary(json: JSONObject): LessonSummary = LessonSummary(
        id = json.reqInt("id"),
        ownerUserId = json.reqString("ownerUserId"),
        title = json.reqString("title"),
        description = json.nullableString("description"),
        sourceLang = json.reqString("sourceLang"),
        targetLang = json.reqString("targetLang"),
        sortOrder = json.reqInt("sortOrder"),
        createdAt = json.nullableString("createdAt"),
        updatedAt = json.nullableString("updatedAt"),
        role = json.reqString("role"),
        wordCount = json.reqInt("wordCount"),
    )

    private fun parseWord(json: JSONObject): Word = Word(
        id = json.reqInt("id"),
        lessonId = json.reqInt("lessonId"),
        sourceText = json.reqString("sourceText"),
        targetText = json.reqString("targetText"),
        exampleSource = json.nullableString("exampleSource"),
        exampleTarget = json.nullableString("exampleTarget"),
        sortOrder = json.reqInt("sortOrder"),
        createdAt = json.nullableString("createdAt"),
        box = json.reqInt("box"),
        dueDate = json.nullableString("dueDate"),
        lastReviewedAt = json.nullableString("lastReviewedAt"),
        correctCount = json.reqInt("correctCount"),
        wrongCount = json.reqInt("wrongCount"),
        seen = json.reqBool("seen"),
    )

    private fun parseSessionState(json: JSONObject): SessionState = SessionState(
        sessionId = json.reqInt("sessionId"),
        finished = json.reqBool("finished"),
        question = json.nullableObject("question")?.let(::parseQuestion),
        index = json.reqInt("index"),
        total = json.reqInt("total"),
        summary = json.nullableObject("summary")?.let(::parseSummary),
    )

    private fun parseQuestion(json: JSONObject): QuizQuestion {
        val exercise = when (json.reqString("exercise")) {
            ExerciseKind.QCM.wire -> ExerciseKind.QCM
            ExerciseKind.TYPING.wire -> ExerciseKind.TYPING
            else -> malformed()
        }
        val direction = when (json.reqString("direction")) {
            QuestionDirection.EN_FR.wire -> QuestionDirection.EN_FR
            QuestionDirection.FR_EN.wire -> QuestionDirection.FR_EN
            else -> malformed()
        }
        val options = if (json.has("options") && !json.isNull("options")) {
            json.reqArray("options").objects().map(::parseOption)
        } else {
            emptyList()
        }
        return QuizQuestion(
            wordId = json.reqInt("wordId"),
            exercise = exercise,
            direction = direction,
            prompt = json.reqString("prompt"),
            options = options,
            index = json.reqInt("index"),
            total = json.reqInt("total"),
        )
    }

    private fun parseOption(json: JSONObject): QuestionOption = QuestionOption(
        wordId = json.reqInt("wordId"),
        text = json.reqString("text"),
    )

    private fun parseSummary(json: JSONObject): SessionSummary = SessionSummary(
        total = json.reqInt("total"),
        firstTryCorrect = json.reqInt("firstTryCorrect"),
        wrongWords = json.reqArray("wrongWords").objects().map(::parseWrongWord),
    )

    private fun parseWrongWord(json: JSONObject): WrongWord = WrongWord(
        wordId = json.reqInt("wordId"),
        sourceText = json.reqString("sourceText"),
        targetText = json.reqString("targetText"),
    )

    /** `byBox` is a JSON object with keys `"1"`..`"5"`; missing keys count as 0. */
    private fun parseByBox(json: JSONObject): Map<Int, Int> =
        (1..5).associateWith { box -> json.optInt(box.toString(), 0) }

    private fun parseObject(body: String): JSONObject = try {
        JSONObject(body.trim())
    } catch (_: Exception) {
        malformed()
    }

    private fun parseArray(body: String): JSONArray = try {
        JSONArray(body.trim())
    } catch (_: Exception) {
        malformed()
    }

    private fun JSONArray.objects(): List<JSONObject> =
        (0 until length()).map { index -> optJSONObject(index) ?: malformed() }

    private fun JSONObject.reqInt(key: String): Int {
        if (!has(key) || isNull(key)) malformed()
        return try {
            getInt(key)
        } catch (_: Exception) {
            malformed()
        }
    }

    private fun JSONObject.reqBool(key: String): Boolean {
        if (!has(key) || isNull(key)) malformed()
        return try {
            getBoolean(key)
        } catch (_: Exception) {
            malformed()
        }
    }

    private fun JSONObject.reqString(key: String): String {
        if (!has(key) || isNull(key)) malformed()
        return try {
            getString(key)
        } catch (_: Exception) {
            malformed()
        }
    }

    private fun JSONObject.reqObject(key: String): JSONObject {
        if (!has(key) || isNull(key)) malformed()
        return optJSONObject(key) ?: malformed()
    }

    private fun JSONObject.reqArray(key: String): JSONArray {
        if (!has(key) || isNull(key)) malformed()
        return optJSONArray(key) ?: malformed()
    }

    private fun JSONObject.nullableInt(key: String): Int? {
        if (!has(key)) malformed()
        if (isNull(key)) return null
        return reqInt(key)
    }

    private fun JSONObject.nullableString(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return try {
            getString(key)
        } catch (_: Exception) {
            malformed()
        }
    }

    private fun JSONObject.nullableObject(key: String): JSONObject? {
        if (!has(key) || isNull(key)) return null
        return optJSONObject(key) ?: malformed()
    }

    private fun malformed(): Nothing = throw ApiFailureException(ApiFailure.Malformed)
}
