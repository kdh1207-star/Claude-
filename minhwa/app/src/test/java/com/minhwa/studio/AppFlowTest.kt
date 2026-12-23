package com.minhwa.studio

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minhwa.studio.data.Artwork
import com.minhwa.studio.data.FormReader
import com.minhwa.studio.data.Student
import com.minhwa.studio.ui.ThousandsSeparator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.json.JSONArray
import org.json.JSONObject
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

    /** 신청서를 직접 적어 저장한다 */
    @Test fun writesAndSavesForm() {
        runBlocking { dao.addStudent(Student(name = "홍길동", startDate = LocalDate.of(2026, 12, 23))) }
        waitFor("신청서 작성")

        rule.onNodeWithText("신청서 작성").performClick()
        waitFor("납부내역")
        rule.onNodeWithText("홍길동").assertIsDisplayed()
        rule.onNodeWithText("교육비").performScrollTo().performTextInput("150000")
        rule.onNodeWithText("150,000").assertIsDisplayed()
        rule.onNodeWithText("현금").performScrollTo().performClick()
        shot("2-form")
        rule.onNodeWithText("저장").performClick()
        waitFor("수강신청서")
        rule.waitUntil(5_000) { runBlocking { dao.students().first() }.single().hasForm }
        assertEquals(
            mapOf("name" to "홍길동", "tuition" to "150000", "payment" to "현금"),
            runBlocking { dao.students().first() }.single().form,
        )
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

    /** 사진은 2048 이하로 줄여 저장하고 키가 없으면 안내한다 */
    @Test fun photoDownscaledAndMissingKeyPrompts() {
        val name = samplePhoto(Color.LTGRAY)
        val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeFile(app.photos.file(name).path, opts)
        assertEquals(2048 to 1024, opts.outWidth to opts.outHeight)

        runBlocking {
            val id = dao.addStudent(Student(name = "이사군", startDate = LocalDate.of(2026, 12, 1)))
            dao.updateForm(id, mapOf("name" to "이사군"), name)
        }
        waitFor("이사군")
        rule.onNodeWithText("수강신청서").performClick()
        waitFor("사진 읽어서 칸 채우기")
        rule.onNodeWithText("사진 읽어서 칸 채우기").performClick()
        waitFor("API 키가 필요해요")
        rule.onNodeWithText("설정 열기").performClick()
        waitFor("Claude API 키")
        shot("5-settings")
    }

    /** AI 결과는 빈칸을 채우고 다른 값은 물어본다 */
    @Test fun aiFillsBlanksAndAsksOnConflict() {
        app.settings.apiKey = "test"
        val answer = JSONObject(mapOf("name" to "박사군", "course" to "민화", "payment" to "카드", "applyDate" to "2026-11-30", "tuition" to "150000"))
        val body = JSONObject().put("stop_reason", "end_turn").put(
            "content", JSONArray().put(JSONObject().put("type", "text").put("text", answer.toString())),
        ).toString()
        val server = MockWebServer().apply { enqueue(MockResponse().setBody(body)); start() }
        app.formReader = FormReader("http://127.0.0.1:${server.port}")
        runBlocking {
            val id = dao.addStudent(Student(name = "박사근", startDate = LocalDate.of(2026, 12, 1)))
            dao.updateForm(id, mapOf("name" to "박사근"), samplePhoto(Color.LTGRAY))
        }
        waitFor("박사근")
        rule.onNodeWithText("수강신청서").performClick()
        waitFor("사진 읽어서 칸 채우기")
        rule.onNodeWithText("사진 읽어서 칸 채우기").performClick()
        waitFor("이미 적힌 내용과 달라요")
        rule.onNodeWithText("사진 내용으로").performClick()
        rule.onNodeWithText("성명").performScrollTo()
        rule.onNodeWithText("박사군").assertIsDisplayed()
        shot("6-ai")
        rule.onNodeWithText("신청일").performScrollTo()
        rule.onNodeWithText("2026.11.30").assertIsDisplayed()
        shot("7-ai-bottom")
        rule.onNodeWithText("저장").performClick()
        rule.waitUntil(5_000) { runBlocking { dao.students().first() }.single().form["payment"] == "카드" }
        server.shutdown()
    }

    /** 천 단위 쉼표 커서 위치가 양방향으로 맞는다 */
    @Test fun thousandsSeparatorOffsets() {
        for (n in 0..9) {
            val t = ThousandsSeparator.filter(AnnotatedString("123456789".take(n)))
            for (i in 0..n) assertEquals(i, t.offsetMapping.transformedToOriginal(t.offsetMapping.originalToTransformed(i)))
            assertEquals(t.text.length, t.offsetMapping.originalToTransformed(n))
        }
    }
}
