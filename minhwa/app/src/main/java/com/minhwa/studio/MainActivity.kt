package com.minhwa.studio

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.minhwa.studio.ui.ArtworkScreen
import com.minhwa.studio.ui.ClassScreen
import com.minhwa.studio.ui.CurriculumScreen
import com.minhwa.studio.ui.FormScreen
import com.minhwa.studio.ui.LessonScreen
import com.minhwa.studio.ui.PrepAddScreen
import com.minhwa.studio.ui.PrepScreen
import com.minhwa.studio.ui.ScheduleScreen
import com.minhwa.studio.ui.StudentListScreen
import com.minhwa.studio.ui.StudentScreen
import com.minhwa.studio.ui.StudioTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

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

    val tabs: @Composable (MainTab) -> Unit = { current ->
        MainTabs(current) { tab ->
            nav.navigate(tab.route) {
                popUpTo(MainTab.STUDENTS.route) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        }
    }

    val studentArg = listOf(navArgument("id") { type = NavType.LongType })
    NavHost(
        nav, startDestination = MainTab.STUDENTS.route,
        enterTransition = { fadeIn(tween(180)) },
        exitTransition = { fadeOut(tween(180)) },
    ) {
        composable(MainTab.STUDENTS.route) { entry ->
            StudentListScreen(
                app,
                onStudent = { entry.once { nav.navigate("student/$it") } },
                onForm = { entry.once { nav.navigate("form/$it") } },
                tabs = { tabs(MainTab.STUDENTS) },
            )
        }
        composable(MainTab.CURRICULUM.route) { CurriculumScreen(app) { tabs(MainTab.CURRICULUM) } }
        composable(MainTab.SCHEDULE.route) { entry ->
            ScheduleScreen(app, { entry.once { nav.navigate("class/${it.date.toEpochDay()}/${it.lesson.id}") } }, { entry.once { nav.navigate("lesson/0/0") } }) { tabs(MainTab.SCHEDULE) }
        }
        composable(MainTab.PREP.route) { entry ->
            PrepScreen(app, { entry.once { nav.navigate("student/$it") } }, { entry.once { nav.navigate("prepAdd/0") } }) { tabs(MainTab.PREP) }
        }
        composable("prepAdd/{id}", studentArg) { entry -> PrepAddScreen(app, entry.id("id")) { entry.once { nav.popBackStack() } } }
        composable("student/{id}", studentArg) { entry ->
            val id = entry.id("id")
            StudentScreen(
                app, id,
                onBack = { entry.once { nav.popBackStack() } },
                onForm = { entry.once { nav.navigate("form/$id") } },
                onArtwork = { artworkId -> entry.once { nav.navigate("artwork/$id/$artworkId") } },
                onLesson = { lessonId -> entry.once { nav.navigate("lesson/$id/$lessonId") } },
                onPrep = { entry.once { nav.navigate("prepAdd/$id") } },
            )
        }
        composable("form/{id}", studentArg) { entry ->
            FormScreen(app, entry.id("id")) { entry.once { nav.popBackStack() } }
        }
        composable(
            "artwork/{studentId}/{artworkId}",
            listOf("studentId", "artworkId").map { navArgument(it) { type = NavType.LongType } },
        ) { entry ->
            ArtworkScreen(app, entry.id("studentId"), entry.id("artworkId")) { entry.once { nav.popBackStack() } }
        }
        composable(
            "class/{date}/{lessonId}",
            listOf("date", "lessonId").map { navArgument(it) { type = NavType.LongType } },
        ) { entry ->
            ClassScreen(
                app, LocalDate.ofEpochDay(entry.id("date")), entry.id("lessonId"),
                onBack = { entry.once { nav.popBackStack() } },
                onStudent = { entry.once { nav.navigate("student/$it") } },
            )
        }
        composable(
            "lesson/{studentId}/{lessonId}",
            listOf("studentId", "lessonId").map { navArgument(it) { type = NavType.LongType } },
        ) { entry ->
            LessonScreen(app, entry.id("studentId"), entry.id("lessonId")) { entry.once { nav.popBackStack() } }
        }
    }
}

private enum class MainTab(val route: String, val label: String, val icon: ImageVector) {
    CURRICULUM("curriculum", "커리큘럼", Icons.AutoMirrored.Filled.List),
    STUDENTS("students", "수강생 관리", Icons.Default.Person),
    SCHEDULE("schedule", "수업 일정", Icons.Default.DateRange),
    PREP("prep", "준비물", Icons.Default.CheckCircle),
}

@Composable
private fun MainTabs(current: MainTab, onSelect: (MainTab) -> Unit) = NavigationBar {
    MainTab.entries.forEach { tab ->
        NavigationBarItem(
            selected = tab == current,
            onClick = { if (tab != current) onSelect(tab) },
            icon = { Icon(tab.icon, null) },
            label = { Text(tab.label, style = MaterialTheme.typography.bodySmall) },
        )
    }
}
