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
}
