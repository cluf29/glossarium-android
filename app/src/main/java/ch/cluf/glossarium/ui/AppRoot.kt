package ch.cluf.glossarium.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.quiz.QuizViewModel
import ch.cluf.glossarium.settings.ConnectionState
import ch.cluf.glossarium.ui.components.GlossariumBottomBar
import ch.cluf.glossarium.ui.components.MainTab
import ch.cluf.glossarium.ui.screens.HomeScreen
import ch.cluf.glossarium.ui.screens.LessonsScreen
import ch.cluf.glossarium.ui.screens.LoginScreen
import ch.cluf.glossarium.ui.screens.QuizScreen
import ch.cluf.glossarium.ui.screens.SettingsScreen
import ch.cluf.glossarium.ui.screens.WordsScreen

/** Screens pushed above the tab bar (quiz, lesson exam and settings). */
sealed interface Dest {
    data object Quiz : Dest
    data class Exam(val lessonId: Int) : Dest
    data object Settings : Dest
}

private fun destKey(dest: Dest): String = when (dest) {
    Dest.Quiz -> "quiz"
    is Dest.Exam -> "exam:${dest.lessonId}"
    Dest.Settings -> "settings"
}

private fun destFromKey(key: String): Dest? = when {
    key == "quiz" -> Dest.Quiz
    key == "settings" -> Dest.Settings
    key.startsWith("exam:") -> key.removePrefix("exam:").toIntOrNull()?.let(Dest::Exam)
    else -> null
}

/**
 * Root switch between the Nextcloud sign-in screen and the student app: a
 * bottom bar with 3 tabs (Accueil, Mes leçons, Mes mots) plus a small in-house
 * stack for the quiz and Réglages. The connection state is derived from the
 * stored preferences; logout or HTTP 401 clears the link, the in-memory
 * library and the open quiz.
 */
@Composable
fun GlossariumAppRoot(container: AppContainer) {
    val prefs = container.prefs
    var connection by remember { mutableStateOf(prefs.connectionState) }
    var notice by remember { mutableStateOf<Int?>(null) }
    var tab by rememberSaveable { mutableStateOf(MainTab.Home) }

    val stackSaver = listSaver<SnapshotStateList<Dest>, String>(
        save = { list -> list.map(::destKey) },
        restore = { keys -> keys.mapNotNull(::destFromKey).toMutableStateList() },
    )
    val stack = rememberSaveable(saver = stackSaver) { mutableStateListOf<Dest>() }

    val quizFactory = remember(container) {
        object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                require(modelClass.isAssignableFrom(QuizViewModel::class.java)) {
                    "Unknown ViewModel class: ${modelClass.name}"
                }
                @Suppress("UNCHECKED_CAST")
                return QuizViewModel(container) as T
            }
        }
    }
    val quizViewModel: QuizViewModel = viewModel(factory = quizFactory)

    val signOut: (Int?) -> Unit = { noticeRes ->
        prefs.clearLink()
        container.library.clear()
        quizViewModel.leave()
        stack.clear()
        tab = MainTab.Home
        notice = noticeRes
        connection = prefs.connectionState
    }

    val popDest: () -> Unit = {
        if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex)
    }

    BackHandler(
        enabled = stack.isNotEmpty() &&
            stack.last() != Dest.Quiz &&
            stack.last() !is Dest.Exam,
    ) {
        popDest()
    }
    BackHandler(enabled = stack.isEmpty() && tab != MainTab.Home) {
        tab = MainTab.Home
    }

    val bottomBar: @Composable () -> Unit = {
        GlossariumBottomBar(selected = tab, onSelect = { tab = it })
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (connection) {
            is ConnectionState.Disconnected -> LoginScreen(
                container = container,
                notice = notice,
                onConnected = {
                    notice = null
                    connection = prefs.connectionState
                },
            )

            is ConnectionState.Connected -> when (val dest = stack.lastOrNull()) {
                null -> when (tab) {
                    MainTab.Home -> HomeScreen(
                        container = container,
                        bottomBar = bottomBar,
                        onStartQuiz = { stack.add(Dest.Quiz) },
                        onStartExam = { lessonId -> stack.add(Dest.Exam(lessonId)) },
                        onOpenLessons = { tab = MainTab.Lessons },
                        onOpenWords = { tab = MainTab.Words },
                        onOpenSettings = { stack.add(Dest.Settings) },
                        onUnauthorized = { signOut(R.string.login_expired) },
                    )

                    MainTab.Lessons -> LessonsScreen(
                        container = container,
                        bottomBar = bottomBar,
                        onStartExam = { lessonId -> stack.add(Dest.Exam(lessonId)) },
                        onUnauthorized = { signOut(R.string.login_expired) },
                    )

                    MainTab.Words -> WordsScreen(
                        container = container,
                        bottomBar = bottomBar,
                        onUnauthorized = { signOut(R.string.login_expired) },
                    )
                }

                Dest.Quiz -> QuizScreen(
                    viewModel = quizViewModel,
                    examLessonId = null,
                    onGoLessons = {
                        popDest()
                        tab = MainTab.Lessons
                    },
                    onGoHome = {
                        popDest()
                        tab = MainTab.Home
                    },
                    onUnauthorized = { signOut(R.string.login_expired) },
                )

                is Dest.Exam -> QuizScreen(
                    viewModel = quizViewModel,
                    examLessonId = dest.lessonId,
                    onGoLessons = {
                        popDest()
                        tab = MainTab.Lessons
                    },
                    onGoHome = {
                        popDest()
                        tab = MainTab.Home
                    },
                    onUnauthorized = { signOut(R.string.login_expired) },
                )

                Dest.Settings -> SettingsScreen(
                    container = container,
                    onBack = popDest,
                    onLogout = { signOut(null) },
                )
            }
        }
    }
}
