package com.minhwa.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.activity.ComponentActivity
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minhwa.studio.data.Crop
import com.minhwa.studio.data.CropHandle
import com.minhwa.studio.data.PhotoEdit
import com.minhwa.studio.data.drag
import com.minhwa.studio.ui.PhotoEditor
import com.minhwa.studio.ui.StudioTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog
import java.io.File

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-w390dp-h844dp-xhdpi")
class PhotoEditorTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val names = mapOf(Color.RED to "R", Color.GREEN to "G", Color.BLUE to "B", Color.YELLOW to "Y")

    /** 400×200. 왼쪽 위부터 시계 방향으로 빨강, 초록, 파랑, 노랑. */
    private fun sample() = Bitmap.createBitmap(400, 200, Bitmap.Config.ARGB_8888).also {
        val c = Canvas(it)
        fun box(color: Int, x: Float, y: Float) = c.drawRect(x, y, x + 200, y + 100, Paint().apply { this.color = color })
        box(Color.RED, 0f, 0f)
        box(Color.GREEN, 200f, 0f)
        box(Color.BLUE, 200f, 100f)
        box(Color.YELLOW, 0f, 100f)
    }

    /** 네 모서리 근처의 색을 왼쪽 위부터 시계 방향으로. */
    private fun PhotoEdit.corners(): String = apply(sample(), 2048).let { b ->
        val (x, y) = b.width / 8 to b.height / 8
        listOf(x to y, b.width - x to y, b.width - x to b.height - y, x to b.height - y)
            .joinToString("") { (px, py) -> names[b.getPixel(px, py)] ?: "?" }
    }

    @Test fun rotatesAndFlips() {
        val e = PhotoEdit()
        assertEquals("RGBY", e.corners())
        assertEquals("YRGB", e.rotate().corners())
        assertEquals("GRYB", e.flipHorizontal().corners())
        assertEquals("YBGR", e.flipVertical().corners())
        // 돌린 뒤 뒤집어도 "지금 보이는 모습" 기준이어야 한다.
        assertEquals("RYBG", e.rotate().flipHorizontal().corners())
        assertEquals("BGRY", e.rotate().flipVertical().corners())
        assertEquals("GRYB", e.flipVertical().rotate().rotate().corners())
        assertEquals(e, e.rotate().rotate().rotate().rotate())
        assertEquals(200 to 400, e.rotate().apply(sample(), 2048).let { it.width to it.height })
        assertEquals(100 to 50, e.apply(sample(), 100).let { it.width to it.height })
    }

    @Test fun cropFollowsRotationAndFlip() {
        val topLeft = PhotoEdit(crop = Crop(0f, 0f, .5f, .5f))
        for (e in listOf(topLeft, topLeft.rotate(), topLeft.flipHorizontal(), topLeft.rotate().flipVertical(), topLeft.rotate().rotate())) {
            assertEquals("RRRR", e.corners())
        }
        assertEquals(200 to 100, topLeft.apply(sample(), 2048).let { it.width to it.height })
    }

    @Test fun straightenLeavesNoEmptyCorners() {
        for (angle in listOf(-45f, -12.5f, 3f, 30f, 45f)) for (e in listOf(PhotoEdit(angle = angle), PhotoEdit(quarters = 1, angle = angle))) {
            val b = e.apply(sample(), 2048)
            for ((x, y) in listOf(0 to 0, b.width - 1 to 0, 0 to b.height - 1, b.width - 1 to b.height - 1)) {
                assertTrue("$angle ($x,$y)", Color.alpha(b.getPixel(x, y)) > 200)
            }
        }
    }

    @Test fun cropDragStaysInside() {
        assertEquals(Crop(0f, 0f, .5f, 1f), Crop().drag(CropHandle(1, 0), -.5f, .3f))
        assertEquals(Crop(.9f, 0f, 1f, 1f), Crop().drag(CropHandle(-1, 0), 5f, 0f))
        assertEquals(Crop(.5f, .5f, 1f, 1f), Crop(.25f, .25f, .75f, .75f).drag(CropHandle(0, 0), 9f, 9f))
    }

    /** 갤럭시 3버튼(48dp)이 있는 폰에서 편집 도구가 그 자리를 비켜난다 */
    @Test fun controlsStayAboveNavigationButtons() {
        val density = rule.activity.resources.displayMetrics.density
        val nav = (48 * density).toInt()
        rule.runOnUiThread { WindowCompat.setDecorFitsSystemWindows(rule.activity.window, false) }
        rule.setContent {
            StudioTheme { PhotoEditor("사진 편집", "a", { sample() }, false, "다음", {}, {}, {}) }
        }
        rule.runOnUiThread {
            val type = WindowInsetsCompat.Type.navigationBars()
            val insets = WindowInsetsCompat.Builder().setInsets(type, Insets.of(0, 0, 0, nav))
                .setInsetsIgnoringVisibility(type, Insets.of(0, 0, 0, nav)).build()
            ViewCompat.dispatchApplyWindowInsets(rule.activity.findViewById(android.R.id.content), insets)
        }
        rule.waitForIdle()
        val window = ShadowDialog.getLatestDialog().window!!
        val limit = window.decorView.height - nav
        for (label in listOf("90° 회전", "나머지는 편집 없이 모두 등록")) {
            assertTrue(label, rule.onNodeWithText(label).fetchSemanticsNode().boundsInRoot.bottom <= limit)
        }
        // 눈금자는 버튼 자리에서 넉넉히 떨어져 있어야 한다.
        val ruler = rule.onNodeWithContentDescription("각도 조절").fetchSemanticsNode().boundsInRoot.bottom
        assertTrue("$ruler", ruler <= limit - 100 * density)
        shot("9-editor-nav")
    }

    private fun shot(name: String) {
        val dir = System.getProperty("shotDir") ?: return
        val view = ShadowDialog.getLatestDialog().window!!.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bmp)) }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun editorControlsWork() {
        var result: PhotoEdit? = null
        rule.setContent {
            StudioTheme {
                PhotoEditor("사진 편집 1/3", "a", { sample() }, false, "다음", { result = it }, {}, {})
            }
        }
        rule.onNodeWithText("처음으로").assertIsNotEnabled()
        rule.onNodeWithContentDescription("자르기 틀").performTouchInput {
            // 390dp 화면에서 좌우 여백 24dp, 사진 높이는 너비의 절반.
            val w = width - 48 * density
            val from = Offset(24 * density, height / 2 - w / 4)
            swipe(from, from + Offset(w / 4, w / 8), 300)
        }
        rule.onNodeWithContentDescription("각도 조절").performTouchInput { swipe(center, center - Offset(90 * density, 0f), 300) }
        rule.onNodeWithText("좌우 반전").performClick()
        shot("9-editor")
        rule.onNodeWithText("다음").performClick()
        val e = result!!
        assertTrue("$e", e.mirrored && e.angle in -11f..-7f)
        assertTrue("$e", e.crop.right in .74f..<.85f && e.crop.top in .1f..<.27f && e.crop.left == 0f && e.crop.bottom == 1f)

        rule.onNodeWithText("처음으로").performClick()
        rule.onNodeWithText("다음").performClick()
        assertEquals(PhotoEdit(), result)
        rule.onNodeWithText("취소").performClick()
        rule.onNodeWithText("사진을 등록하지 않고 나갈까요?").assertExists()
    }
}
