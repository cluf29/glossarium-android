package ch.cluf.glossarium.core

import ch.cluf.glossarium.data.api.Gamification
import ch.cluf.glossarium.data.api.GamificationBadge
import ch.cluf.glossarium.data.api.LessonExam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneOffset

class GamificationFormatTest {

    private fun gamification(
        xp: Int = 430,
        levelMinXp: Int = 250,
        nextLevelXp: Int? = 450,
    ) = Gamification(
        xp = xp,
        level = 3,
        levelName = "Explorateur",
        levelMinXp = levelMinXp,
        nextLevelXp = nextLevelXp,
        streak = 4,
        bestStreak = 6,
        daysActive = 12,
        sessionsFinished = 18,
        lessonsValidated = 2,
        badges = listOf(
            GamificationBadge("first-session", "Première session", "🎉", true),
            GamificationBadge("mastered-10", "10 mots maîtrisés", "🧠", false),
        ),
    )

    private fun lessonExam(
        unlocked: Boolean = true,
        locked: Boolean = false,
        open: Boolean = false,
        validated: Boolean = false,
        canRetry: Boolean = true,
    ) = LessonExam(
        unlocked = unlocked,
        open = open,
        validated = validated,
        validatedAt = null,
        attempts = 0,
        lastPercent = null,
        lastAttemptAt = null,
        bestPercent = null,
        canRetry = canRetry,
        retryFrom = null,
        required = 8,
        passPercent = 80,
        locked = locked,
    )

    @Test
    fun `level label and xp fraction follow the level thresholds`() {
        assertEquals("Niveau 3", levelLabel(3, "Niveau %1\$d"))
        assertEquals(0.9f, xpProgressFraction(gamification()), 0.0001f)
        assertEquals(0f, xpProgressFraction(xp = 200, levelMinXp = 250, nextLevelXp = 450), 0.0001f)
        assertEquals(1f, xpProgressFraction(xp = 600, levelMinXp = 250, nextLevelXp = 450), 0.0001f)
        // Max level (nextLevelXp null) is a full bar.
        assertEquals(1f, xpProgressFraction(gamification(xp = 5000, levelMinXp = 5000, nextLevelXp = null)), 0.0001f)
        // Defensive: an inconsistent span is full rather than NaN/infinite.
        assertEquals(1f, xpProgressFraction(xp = 10, levelMinXp = 100, nextLevelXp = 100), 0.0001f)
    }

    @Test
    fun `xp label shows progress or max level with the French templates`() {
        assertEquals(
            "430 / 450 XP",
            xpProgressText(
                xp = 430,
                nextLevelXp = 450,
                maxTemplate = "%1\$d XP — niveau max !",
                progressTemplate = "%1\$d / %2\$d XP",
            ),
        )
        assertEquals(
            "5000 XP — niveau max !",
            xpProgressText(
                xp = 5000,
                nextLevelXp = null,
                maxTemplate = "%1\$d XP — niveau max !",
                progressTemplate = "%1\$d / %2\$d XP",
            ),
        )
    }

    @Test
    fun `streak text handles no streak, one day and many days`() {
        val none = "Pas encore de série : fais ta session aujourd’hui !"
        val one = "1 jour d’affilée"
        val many = "%1\$d jours d’affilée"
        assertEquals(none, streakText(0, none, one, many))
        assertEquals(one, streakText(1, none, one, many))
        assertEquals("4 jours d’affilée", streakText(4, none, one, many))
    }

    @Test
    fun `badge labels distinguish unlocked and locked badges`() {
        assertEquals(
            "Badge débloqué : Première session",
            badgeLabel(
                unlocked = true,
                title = "Première session",
                unlockedTemplate = "Badge débloqué : %1\$s",
                lockedTemplate = "Badge verrouillé : %1\$s",
            ),
        )
        assertEquals(
            "Badge verrouillé : 10 mots maîtrisés",
            badgeLabel(
                unlocked = false,
                title = "10 mots maîtrisés",
                unlockedTemplate = "Badge débloqué : %1\$s",
                lockedTemplate = "Badge verrouillé : %1\$s",
            ),
        )
        val badges = gamification().badges
        assertEquals(true, badges[0].unlocked)
        assertEquals("🧠", badges[1].emoji)
        assertEquals(false, badges[1].unlocked)
    }

    @Test
    fun `pickIndex is deterministic and safe for negative or empty input`() {
        assertEquals(0, pickIndex(0, 4))
        assertEquals(1, pickIndex(5, 4))
        assertEquals(3, pickIndex(-1, 4))
        assertEquals(0, pickIndex(7, 0))
    }

    @Test
    fun `exam ui state follows locked, open, blocked, validated, ready precedence`() {
        assertNull(examUiState(null))
        assertEquals(ExamUiState.LOCKED, examUiState(lessonExam(unlocked = false)))
        assertEquals(ExamUiState.LOCKED, examUiState(lessonExam(unlocked = false, open = true)))
        assertEquals(ExamUiState.OPEN, examUiState(lessonExam(open = true)))
        assertEquals(
            ExamUiState.BLOCKED,
            examUiState(lessonExam(validated = false, canRetry = false)),
        )
        // A validated lesson that failed today is still blocked until tomorrow.
        assertEquals(
            ExamUiState.BLOCKED,
            examUiState(lessonExam(validated = true, canRetry = false)),
        )
        assertEquals(ExamUiState.VALIDATED, examUiState(lessonExam(validated = true)))
        assertEquals(ExamUiState.READY, examUiState(lessonExam()))
    }

    @Test
    fun `path locked exam state takes precedence and is distinct from undiscovered words`() {
        assertEquals(ExamUiState.LOCKED, examUiState(lessonExam(unlocked = false)))
        assertEquals(
            ExamUiState.PATH_LOCKED,
            examUiState(lessonExam(unlocked = true, locked = true)),
        )
        // The previous-lesson lock wins over any other derived state.
        assertEquals(
            ExamUiState.PATH_LOCKED,
            examUiState(lessonExam(unlocked = false, locked = true)),
        )
        assertEquals(
            ExamUiState.PATH_LOCKED,
            examUiState(lessonExam(locked = true, open = true, validated = true)),
        )
    }

    @Test
    fun `exam dates are formatted as dd dot MM dot yyyy`() {
        assertEquals("10.01.2027", formatExamDate("2027-01-10", ZoneOffset.UTC))
        assertEquals("09.01.2027", formatExamDate("2027-01-09T16:05:00+00:00", ZoneOffset.UTC))
        assertEquals("10.01.2027", formatExamDate("2027-01-09T23:30:00+00:00", ZoneOffset.ofHours(1)))
        assertEquals("", formatExamDate(null))
        assertEquals("", formatExamDate(" "))
        assertEquals("demain", formatExamDate("demain"))
    }
}
