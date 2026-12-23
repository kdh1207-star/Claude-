package com.minhwa.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.minhwa.studio.ui.ArtworkScreen
import com.minhwa.studio.ui.FormScreen
import com.minhwa.studio.ui.SettingsScreen
import com.minhwa.studio.ui.StudentListScreen
import com.minhwa.studio.ui.StudentScreen
import com.minhwa.studio.ui.StudioTheme
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val transparent = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.light(transparent, transparent), SystemBarStyle.light(transparent, transparent))
        val app = application as App
        if (savedInstanceState == null) {
            lifecycleScope.launch { app.photos.sweep(app.db.dao().usedFiles()) }
        }
        setContent { StudioTheme { Navigation(app) } }
    }
}

private fun NavBackStackEntry.id(name: String) = arguments!!.getLong(name)

@Composable
private fun Navigation(app: App) {
    val nav = rememberNavController()
    // 버튼을 빠르게 두 번 눌러도 화면이 두 번 열리거나 닫히지 않게 한다.
    fun NavBackStackEntry.once(action: () -> Unit) {
        if (lifecycle.currentState == Lifecycle.State.RESUMED) action()
    }

    val studentArg = listOf(navArgument("id") { type = NavType.LongType })
    NavHost(nav, startDestination = "students") {
        composable("students") { entry ->
            StudentListScreen(
                app,
                onStudent = { entry.once { nav.navigate("student/$it") } },
                onForm = { entry.once { nav.navigate("form/$it") } },
                onSettings = { entry.once { nav.navigate("settings") } },
            )
        }
        composable("student/{id}", studentArg) { entry ->
            val id = entry.id("id")
            StudentScreen(
                app, id,
                onBack = { entry.once { nav.popBackStack() } },
                onForm = { entry.once { nav.navigate("form/$id") } },
                onArtwork = { artworkId -> entry.once { nav.navigate("artwork/$id/$artworkId") } },
            )
        }
        composable("form/{id}", studentArg) { entry ->
            FormScreen(
                app, entry.id("id"),
                onBack = { entry.once { nav.popBackStack() } },
                onSettings = { entry.once { nav.navigate("settings") } },
            )
        }
        composable(
            "artwork/{studentId}/{artworkId}",
            listOf("studentId", "artworkId").map { navArgument(it) { type = NavType.LongType } },
        ) { entry ->
            ArtworkScreen(app, entry.id("studentId"), entry.id("artworkId")) { entry.once { nav.popBackStack() } }
        }
        composable("settings") { entry -> SettingsScreen(app) { entry.once { nav.popBackStack() } } }
    }
}
