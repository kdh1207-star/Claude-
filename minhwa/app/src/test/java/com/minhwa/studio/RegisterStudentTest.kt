package com.minhwa.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File
import java.time.Duration
import java.time.LocalDate

/**
 * 수강생 등록 창 테스트. 대화상자 안에 입력칸이 있으면 Compose 테스트 규칙이 Robolectric에서
 * 끝없이 기다리므로(앱과 무관한 도구의 한계) 화면 요소를 직접 찾아 조작한다.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-w390dp-h844dp-xhdpi")
class RegisterStudentTest {
    private fun settle() = repeat(10) {
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(100))
        Thread.sleep(20)
    }

    private fun View.nodes(): List<SemanticsNode> = when (this) {
        is RootForTest -> semanticsOwner.rootSemanticsNode.flatten()
        is ViewGroup -> (0 until childCount).flatMap { getChildAt(it).nodes() }
        else -> emptyList()
    }

    private fun SemanticsNode.flatten(): List<SemanticsNode> = listOf(this) + children.flatMap { it.flatten() }

    private fun View.node(label: String) = nodes().first { n ->
        n.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text == label } ||
            label in n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
    }

    private fun View.click(label: String) {
        node(label).config[SemanticsActions.OnClick].action!!()
        settle()
    }

    private fun View.disabled(label: String) = SemanticsProperties.Disabled in node(label).config

    private fun View.shot(name: String) {
        val dir = System.getProperty("shotDir") ?: return
        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        draw(Canvas(bmp))
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun registersStudentThroughDialog() {
        val dao = ApplicationProvider.getApplicationContext<App>().db.dao()
        ActivityScenario.launch(MainActivity::class.java).onActivity { activity ->
            val screen = activity.window.decorView
            settle()
            screen.click("수강생 등록")
            val dialog = ShadowDialog.getLatestDialog().window!!.decorView
            assertTrue(dialog.disabled("저장"))
            dialog.node("이름 (실명)").config[SemanticsActions.SetText].action!!(AnnotatedString(" 홍길동 "))
            settle()
            dialog.shot("0-register")
            dialog.click("저장")
            screen.node("홍길동")
            screen.node("신청서 등록")
            screen.shot("1-list")
            val saved = runBlocking { dao.students().first() }.single().student
            assertEquals("홍길동" to LocalDate.now(), saved.name to saved.startDate)
        }
    }
}
