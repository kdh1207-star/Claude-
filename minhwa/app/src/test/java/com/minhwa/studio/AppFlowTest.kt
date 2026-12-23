package com.minhwa.studio

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.minhwa.studio.data.Artwork
import com.minhwa.studio.data.Lesson
import com.minhwa.studio.data.PhotoEdit
import com.minhwa.studio.data.PrepItem
import com.minhwa.studio.data.Student
import com.minhwa.studio.data.trimBottom
import com.minhwa.studio.ui.weekday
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
        return runBlocking { app.photos.finish(app.photos.import(Uri.fromFile(file)), PhotoEdit()) }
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
        rule.waitUntil(5_000) { rule.onAllNodesWithText("사진 삭제").fetchSemanticsNodes().size == 2 }
        shot("2-form")
        rule.onAllNodesWithText("사진 삭제")[0].performClick()
        rule.onNodeWithText("정말 삭제할까요?").assertExists()
        rule.onNodeWithText("취소").performClick()
        assertEquals(2, runBlocking { dao.usedFiles() }.size)
        rule.onAllNodesWithText("사진 삭제")[0].performClick()
        rule.onNodeWithText("삭제").performClick()
        rule.waitUntil(5_000) { runBlocking { dao.usedFiles() } == listOf(old) }
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("신청서 보기")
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
        rule.onNodeWithText("보기: 크게").performClick()
        rule.onNodeWithText("2열로 작게").performClick()
        shot("3-student-grid")
        rule.onNodeWithText("보기: 2열로 작게").performClick()
        rule.onNodeWithText("목록").performClick()
        shot("3-student-list")
        assertEquals("LIST", app.uiPrefs.getString("artView", null))
        rule.onNodeWithText("모란도").performClick()
        waitFor("끝낸 날")
        shot("4-artwork")
        rule.onNode(hasSetTextAction() and hasText("모란도")).performTextInput("궁")
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("저장하지 않고 나갈까요?")
        rule.onNodeWithText("계속 작성").performClick()
        rule.onNodeWithText("저장").performClick()
        waitFor("2점")
        val saved = runBlocking { dao.artworks(id).first() }[1]
        assertTrue(saved.artwork.title.contains("궁"))
        assertEquals(2, saved.files.size)

        rule.onNodeWithContentDescription("더보기").performClick()
        shot("3-menu")
        rule.onNodeWithText("수강생 삭제").performClick()
        rule.onNodeWithText("삭제").performClick()
        waitFor("아직 등록된 수강생이 없어요")
        assertEquals(emptyList<String>(), runBlocking { dao.usedFiles() })
    }

    /** 수업을 추가하면 시간표와 목록에 나오고, 하루만 휴강할 수 있다 */
    @Test fun lessonShowsInScheduleAndCanBeSkipped() {
        val today = LocalDate.now()
        val monday = today.minusDays(today.dayOfWeek.value - 1L)
        val id = runBlocking {
            for (i in 1..3) {
                val other = dao.addStudent(Student(name = listOf("이난초", "박국화", "최대나")[i - 1], startDate = today))
                dao.saveLesson(Lesson(0, other, monday.plusDays(if (i == 3) 3 else 1), if (i == 3) 660 else 600, if (i == 3) 780 else 720, true))
            }
            dao.addStudent(Student(name = "홍길동", startDate = today))
        }
        waitFor("홍길동")
        rule.onNodeWithText("홍길동").performClick()
        waitFor("0점")
        rule.onNodeWithText("수업").performClick()
        waitFor("예정된 수업이 없어요")
        rule.onNodeWithText("수업 추가").performClick()
        waitFor("매주 반복")
        shot("5-lesson-edit")
        rule.onNodeWithText("저장").performClick()
        waitFor("매주 ${today.weekday()}요일")
        waitFor("다가오는 수업")
        shot("5-lessons")
        val saved = runBlocking { dao.lessons().first() }.single { it.student.id == id }.lesson
        assertEquals(Lesson(saved.id, id, today, 840, 960, true), saved)

        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("수강생 4명")
        rule.onNodeWithText("수업 일정").performClick()
        waitFor("2:00~")
        shot("6-timetable")
        rule.onNodeWithText("홍길동", useUnmergedTree = true).performClick()
        waitFor("수강생 1명")
        rule.onNodeWithText("휴강하기").performClick()
        waitFor("휴강 취소")
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("2:00~")
        assertEquals(listOf(today), runBlocking { dao.lessons().first() }.single { it.student.id == id }.skips.map { it.date })
        shot("6-timetable-skipped")
        rule.onNodeWithText("목록").performClick()
        waitFor("오늘")
        // 겹치는 수업 묶음에 화실 이름 붙이기
        rule.onNodeWithText("시간표").performClick()
        rule.onNodeWithText("박국화 외\u00a01명", useUnmergedTree = true).performClick()
        waitFor("수강생 2명")
        rule.onNode(hasSetTextAction()).performTextInput("인사동 화실")
        shot("6-class")
        rule.onNodeWithText("이름 저장").performClick()
        rule.waitUntil(5_000) { runBlocking { dao.lessons().first() }.count { it.lesson.name == "인사동 화실" } == 2 }
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("인사동 화실")
        shot("6-timetable-named")
        rule.onNodeWithText("목록").performClick()
        waitFor("박국화, 이난초")
        shot("6-schedule-list")
    }

    /** 수강생별로 적은 준비물이 통합 페이지에 날짜별로 모인다 */
    @Test fun prepItemsGatherByDate() {
        val today = LocalDate.now()
        val (a, b) = runBlocking {
            dao.addStudent(Student(name = "홍길동", startDate = today)) to dao.addStudent(Student(name = "이난초", startDate = today))
        }
        runBlocking {
            dao.addPrep(PrepItem(0, b, today, "연화도 도안"))
            dao.addPrep(PrepItem(0, b, today.plusDays(1), "붓 세트"))
            dao.addPrep(PrepItem(0, a, today.minusDays(2), "칼라본 A4"))
            dao.addPrep(PrepItem(0, a, today.minusDays(3), "물감", done = true))
        }
        waitFor("홍길동")
        rule.onNodeWithText("홍길동").performClick()
        waitFor("0점")
        rule.onNodeWithText("준비물").performClick()
        rule.onNodeWithText("준비물 추가").performClick()
        waitFor("준비할 것")
        rule.onNode(hasSetTextAction() and hasText("준비할 것")).performTextInput("모란도 도안")
        rule.onNodeWithText("저장").performClick()
        waitFor("모란도 도안")
        shot("7-student-prep")
        rule.onNodeWithContentDescription("뒤로").performClick()
        waitFor("수강생 2명")
        rule.onNodeWithText("준비물").performClick()
        waitFor("연화도 도안")
        rule.onNodeWithText("모란도 도안").performClick()
        rule.waitUntil(5_000) { runBlocking { dao.preps().first() }.single { it.item.text == "모란도 도안" }.item.done }
        rule.onNodeWithText("칼라본 A4").assertExists()
        rule.onNodeWithText("물감").assertDoesNotExist()
        shot("7-prep")
        val list = rule.onNode(hasScrollToNodeAction())
        list.performScrollToNode(hasText("지난 완료 항목 1개 보기"))
        rule.onNodeWithText("지난 완료 항목 1개 보기").performClick()
        list.performScrollToNode(hasText("물감"))
        rule.onNodeWithText("물감").assertExists()
    }

    /** 수업 일정·준비물 탭에서 바로 수강생을 골라 추가한다 */
    @Test fun addsFromMainTabs() {
        val today = LocalDate.now()
        val ids = runBlocking { listOf("홍길동", "이난초").map { dao.addStudent(Student(name = it, startDate = today)) } }
        waitFor("수강생 2명")
        rule.onNodeWithText("수업 일정").performClick()
        rule.onNodeWithText("수업 추가").performClick()
        waitFor("눌러서 고르기")
        rule.onNodeWithText("저장").assertIsNotEnabled()
        rule.onNodeWithContentDescription("수강생 선택").performClick()
        rule.onNodeWithText("이난초").performClick()
        rule.onNodeWithText("한 번만").performClick()
        shot("a-lesson-add")
        rule.onNodeWithText("저장").performClick()
        waitFor("2:00~")
        assertEquals(listOf(ids[1]), runBlocking { dao.lessons().first() }.map { it.lesson.studentId })
        runBlocking { dao.saveLesson(Lesson(0, ids[0], today.plusDays(3), 600, 720, true)) }

        rule.onNodeWithText("준비물").performClick()
        rule.onNodeWithText("준비물 추가").performClick()
        waitFor("눌러서 고르기")
        rule.onNode(hasSetTextAction() and hasText("준비할 것")).performTextInput("연꽃 도안")
        rule.onNodeWithText("저장").assertIsNotEnabled()
        rule.onNodeWithContentDescription("수강생 선택").performClick()
        rule.onNodeWithText("홍길동").performClick()
        shot("a-prep-add")
        rule.onNodeWithText("저장").performClick()
        waitFor("연꽃 도안")
        shot("a-prep")
        val item = runBlocking { dao.preps().first() }.single().item
        assertEquals(listOf(ids[0], today.plusDays(3)), listOf(item.studentId, item.date)) // 다음 수업 날에 맞춘다
    }

    /** 커리큘럼 탭이 열리고, 파일을 올리거나 되돌릴 수 있다 */
    @Test fun curriculumOpensAndCanBeReplaced() {
        waitFor("아직 등록된 수강생이 없어요")
        rule.onNodeWithText("커리큘럼").performClick()
        waitFor("파일 바꾸기")
        shot("8-curriculum")
        val bad = File.createTempFile("bad", ".pdf").apply { writeText("not a pdf") }
        assertEquals(false, runBlocking { app.curriculum.replace(Uri.fromFile(bad)) })
        assertEquals(false, app.curriculum.doc.value!!.custom)
        val image = app.photos.file(samplePhoto(Color.rgb(90, 140, 110)))
        assertEquals(true, runBlocking { app.curriculum.replace(Uri.fromFile(image)) })
        waitFor("처음 파일로")
        rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription("커리큘럼 1쪽 크게 보기").fetchSemanticsNodes().isNotEmpty() }
        shot("8-curriculum-image")
        rule.onNodeWithText("처음 파일로").performClick()
        rule.onNodeWithText("되돌리기").performClick()
        rule.waitUntil(5_000) { !app.curriculum.doc.value!!.custom }
    }

    /** PDF 아래쪽의 흰 여백만 잘라 낸다 */
    @Test fun trimsBlankBottom() {
        val bmp = Bitmap.createBitmap(100, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        assertEquals(200, trimBottom(bmp).height)
        bmp.setPixel(50, 99, Color.BLACK)
        assertEquals(104, trimBottom(bmp).height)
    }

    /** 사진은 긴 변 2048 이하로 줄여 저장한다 */
    @Test fun photoDownscaled() {
        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(app.photos.file(samplePhoto(Color.LTGRAY)).path, opts)
        assertEquals(2048 to 1024, opts.outWidth to opts.outHeight)
    }
}
