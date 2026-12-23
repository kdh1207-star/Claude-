package com.minhwa.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minhwa.studio.data.Artwork
import com.minhwa.studio.data.Student
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDate

@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ko-w390dp-h844dp-xhdpi")
class AppFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()
    private val app: App get() = ApplicationProvider.getApplicationContext()
    private val dao get() = app.db.dao()

    private fun waitFor(text: String) =
        rule.waitUntil(10_000) { rule.onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty() }

    /** 화면 확인용. -PshotDir로 폴더를 주면 PNG를 남긴다. */
    private fun shot(name: String) {
        val dir = System.getProperty("shotDir") ?: return
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bmp)) }
        File(dir, "$name.png").outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun samplePhoto(color: Int): String {
        val bmp = Bitmap.createBitmap(3000, 1500, Bitmap.Config.ARGB_8888).apply { eraseColor(color) }
        val file = File.createTempFile("src", ".jpg").apply { outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) } }
        return runBlocking { app.photos.import(Uri.fromFile(file)) }
    }

    /** 신청서 사진은 최근 것이 위에 보이고 지울 수 있다 */
    @Test fun formPhotosNewestFirstAndDelete() {
        val (old, new) = samplePhoto(Color.GRAY) to samplePhoto(Color.LTGRAY)
        val id = runBlocking { dao.addStudent(Student(name = "홍길동", startDate = LocalDate.of(2026, 12, 23))) }
        waitFor("신청서 등록")
        rule.onNodeWithText("신청서 등록").performClick()
        waitFor("사진으로 등록해 주세요")
        shot("2-form-empty")
        runBlocking { dao.addFormPhotos(id, listOf(old)); dao.addFormPhotos(id, listOf(new)) }
        rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription("신청서 사진 삭제").fetchSemanticsNodes().size == 2 }
        shot("2-form")
        rule.onAllNodesWithContentDescription("신청서 사진 삭제")[0].performClick()
        rule.onNodeWithText("삭제").performClick()
        rule.waitUntil(5_000) { runBlocking { dao.usedFiles() } == listOf(old) }
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("수강신청서")
    }

    /** 작품은 최신순으로 보이고 수정과 삭제가 된다 */
    @Test fun artworksNewestFirstEditAndDelete() {
        val id = runBlocking {
            val id = dao.addStudent(Student(name = "김민화", startDate = LocalDate.of(2026, 9, 1)))
            val old = Artwork(0, id, "모란도", LocalDate.of(2026, 9, 1), LocalDate.of(2026, 10, 20), "채색 두 번 올림")
            dao.saveArtwork(old, listOf(samplePhoto(Color.rgb(200, 90, 70)), samplePhoto(Color.GRAY)))
            dao.saveArtwork(old.copy(title = "까치호랑이", startDate = LocalDate.of(2026, 11, 3), endDate = null), emptyList())
            id
        }
        assertEquals(listOf("까치호랑이", "모란도"), runBlocking { dao.artworks(id).first() }.map { it.artwork.title })

        waitFor("김민화")
        rule.onNodeWithText("김민화").performClick()
        waitFor("진행 중")
        shot("3-student")
        rule.onNodeWithText("모란도").performClick()
        waitFor("끝낸 날")
        shot("4-artwork")
        rule.onNode(hasSetTextAction() and hasText("모란도")).performTextInput("궁")
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("저장하지 않고 나갈까요?")
        rule.onNodeWithText("계속 작성").performClick()
        rule.onNodeWithText("저장").performClick()
        waitFor("작품 2점")
        val saved = runBlocking { dao.artworks(id).first() }[1]
        assertTrue(saved.artwork.title.contains("궁"))
        assertEquals(2, saved.files.size)

        rule.onNodeWithContentDescription("수강생 삭제").performClick()
        rule.onNodeWithText("삭제").performClick()
        waitFor("아직 등록된 수강생이 없어요")
        assertEquals(emptyList<String>(), runBlocking { dao.usedFiles() })
    }

    /** 사진은 긴 변 2048 이하로 줄여 저장한다 */
    @Test fun photoDownscaled() {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(app.photos.file(samplePhoto(Color.LTGRAY)).path, opts)
        assertEquals(2048 to 1024, opts.outWidth to opts.outHeight)
    }
}
