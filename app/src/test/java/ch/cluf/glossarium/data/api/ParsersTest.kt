package ch.cluf.glossarium.data.api

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ParsersTest {

    private val questionQcm4 = """
        {
          "wordId": 11,
          "exercise": "qcm",
          "direction": "en_fr",
          "prompt": "cat",
          "options": [
            {"wordId": 11, "text": "chat"},
            {"wordId": 12, "text": "chien"},
            {"wordId": 13, "text": "oiseau"},
            {"wordId": 14, "text": "poisson"}
          ],
          "index": 1,
          "total": 15
        }
    """.trimIndent()

    private val questionQcm2 = """
        {
          "wordId": 11,
          "exercise": "qcm",
          "direction": "en_fr",
          "prompt": "cat",
          "options": [
            {"wordId": 11, "text": "chat"},
            {"wordId": 12, "text": "chien"}
          ],
          "index": 2,
          "total": 15
        }
    """.trimIndent()

    private val questionTyping = """
        {
          "wordId": 12,
          "exercise": "typing",
          "direction": "fr_en",
          "prompt": "chien",
          "index": 3,
          "total": 15
        }
    """.trimIndent()

    private val summaryJson = """
        {
          "total": 3,
          "firstTryCorrect": 2,
          "wrongWords": [
            {"wordId": 12, "sourceText": "dog", "targetText": "chien"}
          ]
        }
    """.trimIndent()

    private fun assertMalformed(block: () -> Unit) {
        try {
            block()
        } catch (e: ApiFailureException) {
            assertEquals(ApiFailure.Malformed, e.failure)
            return
        }
        fail("Expected ApiFailure.Malformed")
    }

    @Test
    fun `parseHome reads counts, current lesson, totals and no open session`() {
        val body = """
            {
              "dueToday": 2,
              "newAvailable": 3,
              "currentLesson": {"id": 7, "title": "Animals", "role": "shared", "seen": 2, "total": 5},
              "totals": {
                "lessons": 2, "words": 8, "seen": 2, "dueToday": 2, "mastered": 1,
                "byBox": {"1": 0, "2": 1, "3": 0, "4": 0, "5": 1}
              },
              "openSession": null,
              "upToDate": false
            }
        """.trimIndent()
        val home = ApiParsers.parseHome(body)
        assertEquals(2, home.dueToday)
        assertEquals(3, home.newAvailable)
        assertFalse(home.upToDate)
        assertNull(home.openSession)
        val lesson = home.currentLesson!!
        assertEquals(7, lesson.id)
        assertEquals("Animals", lesson.title)
        assertEquals("shared", lesson.role)
        assertEquals(2, lesson.seen)
        assertEquals(5, lesson.total)
        assertEquals(2, home.totals.lessons)
        assertEquals(8, home.totals.words)
        assertEquals(2, home.totals.seen)
        assertEquals(2, home.totals.dueToday)
        assertEquals(1, home.totals.mastered)
        assertEquals(mapOf(1 to 0, 2 to 1, 3 to 0, 4 to 0, 5 to 1), home.totals.byBox)
    }

    @Test
    fun `parseHome reads an open session and a null current lesson`() {
        val body = """
            {
              "dueToday": 0,
              "newAvailable": 0,
              "currentLesson": null,
              "totals": {
                "lessons": 2, "words": 8, "seen": 8, "dueToday": 0, "mastered": 4,
                "byBox": {"1": 0, "2": 0, "3": 2, "4": 2, "5": 4}
              },
              "openSession": {
                "sessionId": 42,
                "finished": false,
                "question": $questionQcm4,
                "index": 3,
                "total": 15
              },
              "upToDate": true
            }
        """.trimIndent()
        val home = ApiParsers.parseHome(body)
        assertTrue(home.upToDate)
        assertNull(home.currentLesson)
        val session = home.openSession!!
        assertEquals(42, session.sessionId)
        assertFalse(session.finished)
        assertEquals(3, session.index)
        assertEquals(15, session.total)
        assertEquals(ExerciseKind.QCM, session.question!!.exercise)
        assertEquals(4, session.question.options.size)
        assertNull(session.summary)
    }

    @Test
    fun `parseHome rejects malformed payloads`() {
        assertMalformed { ApiParsers.parseHome("{") }
        assertMalformed { ApiParsers.parseHome("[]") }
        assertMalformed { ApiParsers.parseHome("""{"newAvailable":0,"currentLesson":null,"totals":{},"openSession":null,"upToDate":true}""") }
        assertMalformed {
            ApiParsers.parseHome(
                """{"dueToday":0,"newAvailable":0,"currentLesson":"nope","totals":{"lessons":0,"words":0,"seen":0,"dueToday":0,"mastered":0,"byBox":{}},"openSession":null,"upToDate":true}""",
            )
        }
        assertMalformed {
            ApiParsers.parseHome(
                """{"dueToday":0,"newAvailable":0,"currentLesson":null,"totals":{"lessons":0,"words":0,"seen":0,"dueToday":0,"mastered":0,"byBox":[0,0,0,0,0]},"openSession":null,"upToDate":true}""",
            )
        }
    }

    @Test
    fun `parseProgress reads every lesson and totals by box`() {
        val body = """
            {
              "lessons": [
                {
                  "lessonId": 7, "title": "Animals", "role": "shared",
                  "total": 5, "seen": 2, "dueToday": 1, "mastered": 0,
                  "byBox": {"1": 1, "2": 1, "3": 0, "4": 0, "5": 0}
                },
                {
                  "lessonId": 8, "title": "Colours", "role": "owner",
                  "total": 3, "seen": 3, "dueToday": 0, "mastered": 1,
                  "byBox": {"1": 0, "2": 1, "3": 0, "4": 1, "5": 1}
                }
              ],
              "totals": {
                "total": 8, "seen": 5, "dueToday": 1, "mastered": 1,
                "byBox": {"1": 1, "2": 2, "3": 0, "4": 1, "5": 1}
              }
            }
        """.trimIndent()
        val progress = ApiParsers.parseProgress(body)
        assertEquals(2, progress.lessons.size)
        val animals = progress.lessons[0]
        assertEquals(7, animals.lessonId)
        assertEquals("Animals", animals.title)
        assertEquals("shared", animals.role)
        assertEquals(5, animals.total)
        assertEquals(2, animals.seen)
        assertEquals(1, animals.dueToday)
        assertEquals(0, animals.mastered)
        assertEquals(mapOf(1 to 1, 2 to 1, 3 to 0, 4 to 0, 5 to 0), animals.byBox)
        val colours = progress.lessons[1]
        assertEquals("owner", colours.role)
        assertEquals(1, colours.mastered)
        assertEquals(8, progress.totals.total)
        assertEquals(5, progress.totals.seen)
        assertEquals(1, progress.totals.dueToday)
        assertEquals(1, progress.totals.mastered)
        assertEquals(mapOf(1 to 1, 2 to 2, 3 to 0, 4 to 1, 5 to 1), progress.totals.byBox)
    }

    @Test
    fun `parseProgress rejects malformed payloads`() {
        assertMalformed { ApiParsers.parseProgress("{}") }
        assertMalformed { ApiParsers.parseProgress("""{"lessons":[],"totals":{"total":0,"seen":0,"dueToday":0,"mastered":0}}""") }
    }

    @Test
    fun `parseLessons reads the lesson list`() {
        val body = """
            [
              {
                "id": 7, "ownerUserId": "parent", "title": "Animals", "description": null,
                "sourceLang": "en", "targetLang": "fr", "sortOrder": 1,
                "createdAt": "2027-01-01T10:00:00+00:00", "updatedAt": null,
                "role": "shared", "wordCount": 5
              },
              {
                "id": 8, "ownerUserId": "eleve", "title": "Colours", "description": "Les couleurs",
                "sourceLang": "en", "targetLang": "fr", "sortOrder": 0,
                "createdAt": null, "updatedAt": "2027-01-02T09:00:00+00:00",
                "role": "owner", "wordCount": 3
              }
            ]
        """.trimIndent()
        val lessons = ApiParsers.parseLessons(body)
        assertEquals(2, lessons.size)
        val animals = lessons[0]
        assertEquals(7, animals.id)
        assertEquals("parent", animals.ownerUserId)
        assertEquals("Animals", animals.title)
        assertNull(animals.description)
        assertEquals("en", animals.sourceLang)
        assertEquals("fr", animals.targetLang)
        assertEquals(1, animals.sortOrder)
        assertEquals("2027-01-01T10:00:00+00:00", animals.createdAt)
        assertNull(animals.updatedAt)
        assertEquals("shared", animals.role)
        assertEquals(5, animals.wordCount)
        val colours = lessons[1]
        assertEquals("Les couleurs", colours.description)
        assertEquals("owner", colours.role)
        assertEquals(3, colours.wordCount)
    }

    @Test
    fun `parseLessons rejects a non-array or malformed entry`() {
        assertMalformed { ApiParsers.parseLessons("{}") }
        assertMalformed { ApiParsers.parseLessons("""[{"id": 1, "title": "Animals"}]""") }
        assertMalformed { ApiParsers.parseLessons("""[42]""") }
    }

    @Test
    fun `parseLessonDetail reads lesson fields and words with progress`() {
        val body = """
            {
              "id": 7, "ownerUserId": "parent", "title": "Animals", "description": "Les animaux",
              "sourceLang": "en", "targetLang": "fr", "sortOrder": 1,
              "createdAt": "2027-01-01T10:00:00+00:00", "updatedAt": null,
              "role": "shared", "wordCount": 2,
              "words": [
                {
                  "id": 11, "lessonId": 7, "sourceText": "cat", "targetText": "chat",
                  "exampleSource": "The cat sleeps.", "exampleTarget": "Le chat dort.",
                  "sortOrder": 0, "createdAt": "2027-01-01T10:00:00+00:00",
                  "box": 2, "dueDate": "2027-01-02", "lastReviewedAt": "2027-01-01T12:00:00+00:00",
                  "correctCount": 3, "wrongCount": 1, "seen": true
                },
                {
                  "id": 12, "lessonId": 7, "sourceText": "dog", "targetText": "chien",
                  "exampleSource": null, "exampleTarget": null,
                  "sortOrder": 1, "createdAt": null,
                  "box": 0, "dueDate": null, "lastReviewedAt": null,
                  "correctCount": 0, "wrongCount": 0, "seen": false
                }
              ]
            }
        """.trimIndent()
        val detail = ApiParsers.parseLessonDetail(body)
        assertEquals(7, detail.lesson.id)
        assertEquals("Animals", detail.lesson.title)
        assertEquals("shared", detail.lesson.role)
        assertEquals(2, detail.lesson.wordCount)
        assertEquals(2, detail.words.size)
        val cat = detail.words[0]
        assertEquals(11, cat.id)
        assertEquals("cat", cat.sourceText)
        assertEquals("chat", cat.targetText)
        assertEquals("The cat sleeps.", cat.exampleSource)
        assertEquals("Le chat dort.", cat.exampleTarget)
        assertEquals(2, cat.box)
        assertEquals("2027-01-02", cat.dueDate)
        assertEquals("2027-01-01T12:00:00+00:00", cat.lastReviewedAt)
        assertEquals(3, cat.correctCount)
        assertEquals(1, cat.wrongCount)
        assertTrue(cat.seen)
        val dog = detail.words[1]
        assertNull(dog.exampleSource)
        assertNull(dog.exampleTarget)
        assertEquals(0, dog.box)
        assertNull(dog.dueDate)
        assertNull(dog.lastReviewedAt)
        assertEquals(0, dog.correctCount)
        assertFalse(dog.seen)
    }

    @Test
    fun `parseLessonDetail rejects a missing words array or malformed word`() {
        assertMalformed {
            ApiParsers.parseLessonDetail(
                """{"id":7,"ownerUserId":"parent","title":"Animals","description":null,"sourceLang":"en","targetLang":"fr","sortOrder":1,"createdAt":null,"updatedAt":null,"role":"shared","wordCount":0}""",
            )
        }
        assertMalformed {
            ApiParsers.parseLessonDetail(
                """{"id":7,"ownerUserId":"parent","title":"Animals","description":null,"sourceLang":"en","targetLang":"fr","sortOrder":1,"createdAt":null,"updatedAt":null,"role":"shared","wordCount":1,"words":[{"id":11}]}""",
            )
        }
    }

    @Test
    fun `parseSessionStart reads a session with a QCM question of 4 options`() {
        val start = ApiParsers.parseSessionStart(
            """{"sessionId": 42, "question": $questionQcm4}""",
        )
        assertEquals(42, start.sessionId)
        val q = start.question!!
        assertEquals(11, q.wordId)
        assertEquals(ExerciseKind.QCM, q.exercise)
        assertEquals(QuestionDirection.EN_FR, q.direction)
        assertEquals("cat", q.prompt)
        assertEquals(1, q.index)
        assertEquals(15, q.total)
        assertEquals(4, q.options.size)
        assertEquals(QuestionOption(11, "chat"), q.options[0])
        assertEquals(QuestionOption(14, "poisson"), q.options[3])
    }

    @Test
    fun `parseSessionStart accepts a 2-option QCM`() {
        val start = ApiParsers.parseSessionStart("""{"sessionId": 42, "question": $questionQcm2}""")
        assertEquals(2, start.question!!.options.size)
        assertEquals(QuestionOption(12, "chien"), start.question.options[1])
    }

    @Test
    fun `parseSessionStart reads a typing question without options`() {
        val start = ApiParsers.parseSessionStart("""{"sessionId": 42, "question": $questionTyping}""")
        val q = start.question!!
        assertEquals(ExerciseKind.TYPING, q.exercise)
        assertEquals(QuestionDirection.FR_EN, q.direction)
        assertEquals("chien", q.prompt)
        assertTrue(q.options.isEmpty())
        assertEquals(3, q.index)
    }

    @Test
    fun `parseSessionStart reads nothing to do`() {
        val start = ApiParsers.parseSessionStart("""{"sessionId": null, "question": null}""")
        assertNull(start.sessionId)
        assertNull(start.question)
        val other = ApiParsers.parseSessionStart("""{"sessionId": 9, "question": null}""")
        assertEquals(9, other.sessionId)
        assertNull(other.question)
    }

    @Test
    fun `parseSessionStart rejects unknown exercise, direction or missing fields`() {
        assertMalformed { ApiParsers.parseSessionStart("""{"question": null}""") }
        assertMalformed { ApiParsers.parseSessionStart("""{"sessionId": "abc", "question": null}""") }
        assertMalformed {
            ApiParsers.parseSessionStart(
                """{"sessionId": 1, "question": {"wordId": 1, "exercise": "essay", "direction": "en_fr", "prompt": "cat", "index": 1, "total": 2}}""",
            )
        }
        assertMalformed {
            ApiParsers.parseSessionStart(
                """{"sessionId": 1, "question": {"wordId": 1, "exercise": "qcm", "direction": "xx_yy", "prompt": "cat", "index": 1, "total": 2}}""",
            )
        }
        assertMalformed {
            ApiParsers.parseSessionStart(
                """{"sessionId": 1, "question": {"wordId": 1, "exercise": "qcm", "direction": "en_fr", "prompt": "cat", "options": [{"wordId": 1}], "index": 1, "total": 2}}""",
            )
        }
    }

    @Test
    fun `parseSessionState reads an open session`() {
        val state = ApiParsers.parseSessionState(
            """{"sessionId": 42, "finished": false, "question": $questionTyping, "index": 4, "total": 15}""",
        )
        assertEquals(42, state.sessionId)
        assertFalse(state.finished)
        assertEquals("chien", state.question!!.prompt)
        assertEquals(4, state.index)
        assertEquals(15, state.total)
        assertNull(state.summary)
    }

    @Test
    fun `parseSessionState reads a finished session with summary`() {
        val state = ApiParsers.parseSessionState(
            """{"sessionId": 42, "finished": true, "question": null, "index": 15, "total": 15, "summary": $summaryJson}""",
        )
        assertEquals(42, state.sessionId)
        assertTrue(state.finished)
        assertNull(state.question)
        assertEquals(15, state.index)
        assertEquals(15, state.total)
        val summary = state.summary!!
        assertEquals(3, summary.total)
        assertEquals(2, summary.firstTryCorrect)
        assertEquals(1, summary.wrongWords.size)
        assertEquals(WrongWord(12, "dog", "chien"), summary.wrongWords[0])
    }

    @Test
    fun `parseAnswerResult reads feedback with next question`() {
        val result = ApiParsers.parseAnswerResult(
            """{"correct": true, "expected": "chat", "next": $questionQcm2}""",
        )
        assertTrue(result.correct)
        assertEquals("chat", result.expected)
        assertNull(result.summary)
        val next = result.next!!
        assertEquals(11, next.wordId)
        assertEquals(2, next.index)
    }

    @Test
    fun `parseAnswerResult reads a wrong answer and its retry question`() {
        val result = ApiParsers.parseAnswerResult(
            """{"correct": false, "expected": "chat", "next": $questionQcm4, "summary": null}""",
        )
        assertFalse(result.correct)
        assertEquals("chat", result.expected)
        assertEquals(11, result.next!!.wordId)
        assertNull(result.summary)
    }

    @Test
    fun `parseAnswerResult reads the end of session with summary and next null`() {
        val result = ApiParsers.parseAnswerResult(
            """{"correct": false, "expected": "chien", "next": null, "summary": $summaryJson}""",
        )
        assertFalse(result.correct)
        assertEquals("chien", result.expected)
        assertNull(result.next)
        val summary = result.summary!!
        assertEquals(3, summary.total)
        assertEquals(2, summary.firstTryCorrect)
        assertEquals(WrongWord(12, "dog", "chien"), summary.wrongWords[0])
    }

    @Test
    fun `parseAnswerResult rejects malformed payloads`() {
        assertMalformed { ApiParsers.parseAnswerResult("""{"correct": true, "next": null}""") }
        assertMalformed { ApiParsers.parseAnswerResult("""{"correct": "yes", "expected": "chat", "next": null}""") }
        assertMalformed { ApiParsers.parseAnswerResult("""{"correct": true, "expected": "chat", "next": "nope"}""") }
        assertMalformed { ApiParsers.parseAnswerResult("not json") }
    }

    private val questionDictation = """
        {
          "wordId": 42,
          "exercise": "dictation",
          "direction": "fr_en",
          "prompt": "la chaise",
          "spokenText": "chair",
          "index": 4,
          "total": 10
        }
    """.trimIndent()

    private val gamificationJson = """
        {
          "xp": 430,
          "level": 3,
          "levelName": "Explorateur",
          "levelMinXp": 250,
          "nextLevelXp": 450,
          "streak": 4,
          "bestStreak": 6,
          "daysActive": 12,
          "sessionsFinished": 18,
          "lessonsValidated": 2,
          "badges": [
            {"id": "first-session", "title": "Première session", "emoji": "🎉", "unlocked": true},
            {"id": "streak-3", "title": "3 jours d'affilée", "emoji": "🔥", "unlocked": true},
            {"id": "mastered-10", "title": "10 mots maîtrisés", "emoji": "🧠", "unlocked": false}
          ]
        }
    """.trimIndent()

    private val examSummaryJson = """
        {
          "total": 10,
          "firstTryCorrect": 9,
          "wrongWords": [{"wordId": 12, "sourceText": "chair", "targetText": "la chaise"}],
          "xpGained": 140,
          "gamification": $gamificationJson,
          "exam": {
            "lessonId": 3,
            "lessonTitle": "Unit 2 — Animals",
            "percent": 90,
            "required": 8,
            "passPercent": 80,
            "passed": true,
            "alreadyValidated": false
          }
        }
    """.trimIndent()

    @Test
    fun `parseSessionStart reads a dictation question with spokenText and no options`() {
        val start = ApiParsers.parseSessionStart("""{"sessionId": 77, "question": $questionDictation}""")
        assertEquals(77, start.sessionId)
        val q = start.question!!
        assertEquals(42, q.wordId)
        assertEquals(ExerciseKind.DICTATION, q.exercise)
        assertEquals(QuestionDirection.FR_EN, q.direction)
        assertEquals("la chaise", q.prompt)
        assertEquals("chair", q.spokenText)
        assertTrue(q.options.isEmpty())
        assertEquals(4, q.index)
        assertEquals(10, q.total)
    }

    @Test
    fun `parseSessionStart tolerates a dictation question without spokenText`() {
        val body = """
            {
              "sessionId": 77,
              "question": {
                "wordId": 42,
                "exercise": "dictation",
                "direction": "fr_en",
                "prompt": "la chaise",
                "index": 1,
                "total": 2
              }
            }
        """.trimIndent()
        val q = ApiParsers.parseSessionStart(body).question!!
        assertEquals(ExerciseKind.DICTATION, q.exercise)
        assertNull(q.spokenText)
    }

    @Test
    fun `parseExamStart reads lesson, question and exam goal`() {
        val body = """
            {
              "sessionId": 77,
              "lessonId": 3,
              "lessonTitle": "Unit 2 — Animals",
              "question": $questionDictation,
              "exam": {"passPercent": 80, "required": 4, "total": 5}
            }
        """.trimIndent()
        val start = ApiParsers.parseExamStart(body)
        assertEquals(77, start.sessionId)
        assertEquals(3, start.lessonId)
        assertEquals("Unit 2 — Animals", start.lessonTitle)
        assertEquals(ExerciseKind.DICTATION, start.question!!.exercise)
        assertEquals("chair", start.question.spokenText)
        assertEquals(ExamGoal(passPercent = 80, required = 4, total = 5), start.exam)
    }

    @Test
    fun `parseExamStart tolerates null question and absent exam goal`() {
        val start = ApiParsers.parseExamStart(
            """{"sessionId": 77, "lessonId": 3, "lessonTitle": "Unit 2", "question": null}""",
        )
        assertEquals(77, start.sessionId)
        assertNull(start.question)
        assertNull(start.exam)
        assertMalformed { ApiParsers.parseExamStart("""{"sessionId": 77, "lessonId": 3}""") }
        assertMalformed {
            ApiParsers.parseExamStart(
                """{"sessionId": 77, "lessonId": 3, "lessonTitle": "Unit 2", "exam": {"passPercent": "x"}}""",
            )
        }
    }

    @Test
    fun `parseAnswerResult reads an exam summary with xpGained and gamification`() {
        val result = ApiParsers.parseAnswerResult(
            """{"correct": true, "expected": "chair", "next": null, "summary": $examSummaryJson}""",
        )
        val summary = result.summary!!
        assertEquals(10, summary.total)
        assertEquals(9, summary.firstTryCorrect)
        assertEquals(140, summary.xpGained)
        assertEquals(WrongWord(12, "chair", "la chaise"), summary.wrongWords[0])

        val gamification = summary.gamification!!
        assertEquals(430, gamification.xp)
        assertEquals(3, gamification.level)
        assertEquals("Explorateur", gamification.levelName)
        assertEquals(250, gamification.levelMinXp)
        assertEquals(450, gamification.nextLevelXp)
        assertEquals(4, gamification.streak)
        assertEquals(6, gamification.bestStreak)
        assertEquals(12, gamification.daysActive)
        assertEquals(18, gamification.sessionsFinished)
        assertEquals(2, gamification.lessonsValidated)
        assertEquals(3, gamification.badges.size)
        assertEquals(
            GamificationBadge("first-session", "Première session", "🎉", true),
            gamification.badges[0],
        )
        assertEquals("mastered-10", gamification.badges[2].id)
        assertFalse(gamification.badges[2].unlocked)

        val exam = summary.exam!!
        assertEquals(3, exam.lessonId)
        assertEquals("Unit 2 — Animals", exam.lessonTitle)
        assertEquals(90, exam.percent)
        assertEquals(8, exam.required)
        assertEquals(80, exam.passPercent)
        assertTrue(exam.passed)
        assertFalse(exam.alreadyValidated)
    }

    @Test
    fun `parseAnswerResult keeps old 0_1_x summaries without new fields`() {
        val result = ApiParsers.parseAnswerResult(
            """{"correct": false, "expected": "chien", "next": null, "summary": $summaryJson}""",
        )
        val summary = result.summary!!
        assertEquals(3, summary.total)
        assertNull(summary.xpGained)
        assertNull(summary.gamification)
        assertNull(summary.exam)
    }

    @Test
    fun `parseAnswerResult reads a failed exam summary with a null lesson id`() {
        val body = """
            {
              "correct": false,
              "expected": "chair",
              "next": null,
              "summary": {
                "total": 5,
                "firstTryCorrect": 2,
                "wrongWords": [],
                "xpGained": 20,
                "exam": {
                  "lessonId": null,
                  "lessonTitle": null,
                  "percent": 40,
                  "required": 4,
                  "passPercent": 80,
                  "passed": false,
                  "alreadyValidated": false
                }
              }
            }
        """.trimIndent()
        val summary = ApiParsers.parseAnswerResult(body).summary!!
        assertNull(summary.gamification)
        val exam = summary.exam!!
        assertNull(exam.lessonId)
        assertNull(exam.lessonTitle)
        assertEquals(40, exam.percent)
        assertFalse(exam.passed)
    }

    @Test
    fun `parseHome reads gamification and a ready exam`() {
        val body = """
            {
              "dueToday": 0,
              "newAvailable": 0,
              "currentLesson": null,
              "totals": {
                "lessons": 2, "words": 8, "seen": 8, "dueToday": 0, "mastered": 4,
                "byBox": {"1": 0, "2": 0, "3": 2, "4": 2, "5": 4}
              },
              "openSession": null,
              "upToDate": true,
              "examReady": {"lessonId": 3, "title": "Unit 2 — Animals", "open": false},
              "gamification": $gamificationJson
            }
        """.trimIndent()
        val home = ApiParsers.parseHome(body)
        val ready = home.examReady!!
        assertEquals(3, ready.lessonId)
        assertEquals("Unit 2 — Animals", ready.title)
        assertFalse(ready.open)
        assertEquals(430, home.gamification!!.xp)
        assertEquals(3, home.gamification.level)
    }

    @Test
    fun `parseHome reads the exam gate when the exam can be taken`() {
        val body = """
            {
              "dueToday": 2,
              "newAvailable": 0,
              "currentLesson": null,
              "totals": {
                "lessons": 2, "words": 8, "seen": 8, "dueToday": 2, "mastered": 1,
                "byBox": {"1": 0, "2": 1, "3": 0, "4": 0, "5": 1}
              },
              "openSession": null,
              "upToDate": false,
              "examReady": {"lessonId": 3, "title": "Unit 2 — Animals", "open": true},
              "gate": {
                "lessonId": 3,
                "title": "Unit 2 — Animals",
                "open": true,
                "canRetry": true,
                "retryFrom": null
              }
            }
        """.trimIndent()
        val home = ApiParsers.parseHome(body)
        val gate = home.gate!!
        assertEquals(3, gate.lessonId)
        assertEquals("Unit 2 — Animals", gate.title)
        assertTrue(gate.open)
        assertTrue(gate.canRetry)
        assertNull(gate.retryFrom)
    }

    @Test
    fun `parseHome reads a blocked exam gate with its retry date`() {
        val body = """
            {
              "dueToday": 0,
              "newAvailable": 0,
              "currentLesson": null,
              "totals": {
                "lessons": 2, "words": 8, "seen": 8, "dueToday": 0, "mastered": 4,
                "byBox": {"1": 0, "2": 0, "3": 2, "4": 2, "5": 4}
              },
              "openSession": null,
              "upToDate": true,
              "examReady": null,
              "gate": {
                "lessonId": 4,
                "title": "Colours",
                "open": false,
                "canRetry": false,
                "retryFrom": "2027-01-02"
              }
            }
        """.trimIndent()
        val gate = ApiParsers.parseHome(body).gate!!
        assertEquals(4, gate.lessonId)
        assertEquals("Colours", gate.title)
        assertFalse(gate.open)
        assertFalse(gate.canRetry)
        assertEquals("2027-01-02", gate.retryFrom)
    }

    @Test
    fun `parseHome tolerates a null or absent gate`() {
        val base = """
            {
              "dueToday": 0,
              "newAvailable": 0,
              "currentLesson": null,
              "totals": {
                "lessons": 1, "words": 3, "seen": 3, "dueToday": 0, "mastered": 0,
                "byBox": {"1": 3, "2": 0, "3": 0, "4": 0, "5": 0}
              },
              "openSession": null,
              "upToDate": true
            }
        """.trimIndent()
        assertNull(ApiParsers.parseHome(base).gate)
        val withNullGate = base.dropLast(1) + """, "gate": null}"""
        assertNull(ApiParsers.parseHome(withNullGate).gate)
        val malformedGate = base.dropLast(1) + """, "gate": "nope"}"""
        assertMalformed { ApiParsers.parseHome(malformedGate) }
    }

    @Test
    fun `parseHome tolerates a null or absent examReady and gamification`() {
        val body = """
            {
              "dueToday": 1,
              "newAvailable": 2,
              "currentLesson": null,
              "totals": {
                "lessons": 1, "words": 3, "seen": 1, "dueToday": 1, "mastered": 0,
                "byBox": {"1": 1, "2": 0, "3": 0, "4": 0, "5": 0}
              },
              "openSession": null,
              "upToDate": false,
              "examReady": null
            }
        """.trimIndent()
        val home = ApiParsers.parseHome(body)
        assertNull(home.examReady)
        assertNull(home.gamification)
        assertMalformed {
            ApiParsers.parseHome(
                """{"dueToday":1,"newAvailable":0,"currentLesson":null,"totals":{"lessons":0,"words":0,"seen":0,"dueToday":0,"mastered":0,"byBox":{}},"openSession":null,"upToDate":true,"gamification":"nope"}""",
            )
        }
    }

    @Test
    fun `parseProgress reads the exam status of each lesson`() {
        val body = """
            {
              "lessons": [
                {
                  "lessonId": 3, "title": "Unit 2 — Animals", "role": "shared",
                  "total": 10, "seen": 10, "dueToday": 0, "mastered": 4,
                  "byBox": {"1": 0, "2": 0, "3": 2, "4": 4, "5": 4},
                  "exam": {
                    "unlocked": true,
                    "open": false,
                    "validated": true,
                    "validatedAt": "2027-01-08T17:12:00+00:00",
                    "attempts": 2,
                    "lastPercent": 90,
                    "lastAttemptAt": "2027-01-09T16:05:00+00:00",
                    "bestPercent": 100,
                    "canRetry": true,
                    "retryFrom": null,
                    "required": 8,
                    "passPercent": 80
                  }
                },
                {
                  "lessonId": 4, "title": "Colours", "role": "owner",
                  "total": 3, "seen": 1, "dueToday": 0, "mastered": 0,
                  "byBox": {"1": 1, "2": 0, "3": 0, "4": 0, "5": 0},
                  "exam": {
                    "unlocked": false,
                    "locked": true,
                    "open": false,
                    "validated": false,
                    "validatedAt": null,
                    "attempts": 0,
                    "lastPercent": null,
                    "lastAttemptAt": null,
                    "bestPercent": null,
                    "canRetry": false,
                    "retryFrom": null,
                    "required": 3,
                    "passPercent": 80
                  }
                },
                {
                  "lessonId": 5, "title": "Old lesson", "role": "owner",
                  "total": 2, "seen": 2, "dueToday": 0, "mastered": 0,
                  "byBox": {"1": 2, "2": 0, "3": 0, "4": 0, "5": 0}
                }
              ],
              "totals": {
                "total": 15, "seen": 13, "dueToday": 0, "mastered": 4,
                "byBox": {"1": 3, "2": 0, "3": 2, "4": 4, "5": 4}
              }
            }
        """.trimIndent()
        val progress = ApiParsers.parseProgress(body)
        val exam = progress.lessons[0].exam!!
        assertTrue(exam.unlocked)
        assertFalse(exam.locked)
        assertFalse(exam.open)
        assertTrue(exam.validated)
        assertEquals("2027-01-08T17:12:00+00:00", exam.validatedAt)
        assertEquals(2, exam.attempts)
        assertEquals(90, exam.lastPercent)
        assertEquals("2027-01-09T16:05:00+00:00", exam.lastAttemptAt)
        assertEquals(100, exam.bestPercent)
        assertTrue(exam.canRetry)
        assertNull(exam.retryFrom)
        assertEquals(8, exam.required)
        assertEquals(80, exam.passPercent)

        val locked = progress.lessons[1].exam!!
        assertFalse(locked.unlocked)
        assertTrue(locked.locked)
        assertFalse(locked.canRetry)
        assertNull(locked.retryFrom)
        assertNull(locked.validatedAt)
        assertNull(locked.bestPercent)

        assertNull(progress.lessons[2].exam)
    }

    @Test
    fun `parseProgress tolerates a missing locked field on old servers`() {
        val body = """
            {
              "lessons": [
                {
                  "lessonId": 3, "title": "Animals", "role": "shared",
                  "total": 2, "seen": 2, "dueToday": 0, "mastered": 0,
                  "byBox": {"1": 2, "2": 0, "3": 0, "4": 0, "5": 0},
                  "exam": {
                    "unlocked": true, "open": false, "validated": false,
                    "validatedAt": null, "attempts": 0, "lastPercent": null,
                    "lastAttemptAt": null, "bestPercent": null,
                    "canRetry": true, "retryFrom": null, "required": 2, "passPercent": 80
                  }
                }
              ],
              "totals": {
                "total": 2, "seen": 2, "dueToday": 0, "mastered": 0,
                "byBox": {"1": 2, "2": 0, "3": 0, "4": 0, "5": 0}
              }
            }
        """.trimIndent()
        val exam = ApiParsers.parseProgress(body).lessons[0].exam!!
        assertFalse(exam.locked)
        assertTrue(exam.unlocked)
    }

    @Test
    fun `parseSessionState reads optional exam fields and tolerates old responses`() {
        val examState = ApiParsers.parseSessionState(
            """
                {
                  "sessionId": 99,
                  "kind": "exam",
                  "lessonId": 3,
                  "lessonTitle": "Unit 2 — Animals",
                  "finished": true,
                  "question": null,
                  "index": 10,
                  "total": 10,
                  "summary": $examSummaryJson
                }
            """.trimIndent(),
        )
        assertEquals(99, examState.sessionId)
        assertEquals("exam", examState.kind)
        assertEquals(3, examState.lessonId)
        assertEquals("Unit 2 — Animals", examState.lessonTitle)
        assertTrue(examState.finished)
        assertEquals(3, examState.summary!!.exam!!.lessonId)

        val oldState = ApiParsers.parseSessionState(
            """{"sessionId": 42, "finished": false, "question": $questionTyping, "index": 4, "total": 15}""",
        )
        assertNull(oldState.kind)
        assertNull(oldState.lessonId)
        assertNull(oldState.lessonTitle)
        assertNull(oldState.summary)
    }
}
