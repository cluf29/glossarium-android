package ch.cluf.glossarium

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import ch.cluf.glossarium.ui.GlossariumAppRoot
import ch.cluf.glossarium.ui.theme.GlossariumTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = AppContainer.get(this)
        setContent {
            GlossariumTheme {
                GlossariumAppRoot(container)
            }
        }
    }
}
