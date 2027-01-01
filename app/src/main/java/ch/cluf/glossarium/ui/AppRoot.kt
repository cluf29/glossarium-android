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
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import ch.cluf.glossarium.AppContainer
import ch.cluf.glossarium.R
import ch.cluf.glossarium.quiz.QuizViewModel
import ch.cluf.glossarium.settings.ConnectionState
import ch.cluf.glossarium.ui.screens.HomeScreen
import ch.cluf.glossarium.ui.screens.LoginScreen
import ch.cluf.glossarium.ui.screens.PlaceholderScreen
import ch.cluf.glossarium.ui.screens.QuizScreen

/** Screens pushed above the home screen (home navigation stack). */
sealed interface Dest {
    data object Quiz : Dest
    data object Lessons : Dest
    data object Words : Dest
}

private fun destKey(dest: Dest): String = when (dest) {
    Dest.Quiz -> "quiz"
    Dest.Lessons -> "lessons"
    Dest.Words -> "words"
}

private fun destFromKey(key: String): Dest? = when (key) {
    "quiz" -> Dest.Quiz
    "lessons" -> Dest.Lessons
    "words" -> Dest.Words
    else -> null
}

/**
 * Root switch between the Nextcloud sign-in screen and the student app
 * (home + a small in-house navigation stack). The connection state is derived
 * from the stored preferences; logout or HTTP 401 clears the link, the
 * in-memory library and the open quiz.
 */
@Composable
fun GlossariumAppRoot(container: AppContainer) {
    val prefs = container.prefs
    var connection by remember { mutableStateOf(prefs.connectionState) }
    var notice by remember { mutableStateOf<Int?>(null) }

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
        notice = noticeRes
        connection = prefs.connectionState
    }

    BackHandler(enabled = stack.isNotEmpty() && stack.last() != Dest.Quiz) {
        stack.removeAt(stack.lastIndex)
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

            is ConnectionState.Connected -> when (stack.lastOrNull()) {
                null -> HomeScreen(
                    container = container,
                    onStartQuiz = { stack.add(Dest.Quiz) },
                    onOpenLessons = { stack.add(Dest.Lessons) },
                    onOpenWords = { stack.add(Dest.Words) },
                    onLogout = { signOut(null) },
                    onUnauthorized = { signOut(R.string.login_expired) },
                )

                Dest.Quiz -> QuizScreen(
                    viewModel = quizViewModel,
                    onExit = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
                    onUnauthorized = { signOut(R.string.login_expired) },
                )

                Dest.Lessons -> PlaceholderScreen(
                    title = stringResource(R.string.home_lessons),
                    onBack = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
                )

                Dest.Words -> PlaceholderScreen(
                    title = stringResource(R.string.home_words),
                    onBack = { if (stack.isNotEmpty()) stack.removeAt(stack.lastIndex) },
                )
            }
        }
    }
}
