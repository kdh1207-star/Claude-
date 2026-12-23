package com.minhwa.studio

import com.minhwa.studio.data.Lesson
import com.minhwa.studio.data.LessonInfo
import com.minhwa.studio.data.LessonSkip
import com.minhwa.studio.data.Student
import com.minhwa.studio.data.sessions
import com.minhwa.studio.ui.clock
import com.minhwa.studio.ui.layoutDay
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class SessionsTest {
    private val thu = LocalDate.of(2026, 12, 24)
    private fun info(id: Long, date: LocalDate, start: Int, end: Int, weekly: Boolean = true, until: LocalDate? = null, skip: LocalDate? = null) =
        LessonInfo(Lesson(id, id, date, start, end, weekly, until), Student(id, "학생$id", date), listOfNotNull(skip?.let { LessonSkip(id, it) }))

    @Test fun weeklyRepeatsOnSameWeekdayWithinRange() {
        val lesson = listOf(info(1, thu, 840, 960, until = thu.plusWeeks(3), skip = thu.plusWeeks(1)))
        assertEquals(
            listOf(thu to false, thu.plusWeeks(1) to true, thu.plusWeeks(2) to false, thu.plusWeeks(3) to false),
            lesson.sessions(thu.minusDays(30), thu.plusYears(1)).map { it.date to it.skipped },
        )
        for (offset in 1L..7L) assertEquals(thu.plusWeeks(1), lesson.sessions(thu.plusDays(offset), thu.plusDays(offset + 6)).first().date)
        assertEquals(0, lesson.sessions(thu.minusDays(7), thu.minusDays(1)).size)
        assertEquals(0, lesson.sessions(thu.plusDays(1), thu.plusDays(6)).size)
    }

    @Test fun singleLessonAppearsOnce() {
        val lesson = listOf(info(1, thu, 840, 960, weekly = false))
        assertEquals(listOf(thu), lesson.sessions(thu.minusDays(3), thu.plusDays(30)).map { it.date })
        assertEquals(0, lesson.sessions(thu.plusDays(1), thu.plusDays(30)).size)
    }

    @Test fun overlappingLessonsShareOneBlock() {
        val infos = listOf(info(1, thu, 600, 720), info(2, thu, 600, 720), info(3, thu, 660, 780), info(4, thu, 780, 840), info(5, thu, 800, 820, skip = thu))
        val (first, second) = layoutDay(infos.sessions(thu, thu)).also { assertEquals(2, it.size) }
        assertEquals(listOf("학생1 외\u00a02명", 600, 780), listOf(first.title, first.start, first.end))
        assertEquals(listOf("학생4", 780, 840), listOf(second.title, second.start, second.end)) // 5번은 휴강
        val named = infos.map { if (it.lesson.id == 2L) it.copy(lesson = it.lesson.copy(name = "인사동 화실")) else it }
        assertEquals("인사동 화실", layoutDay(named.sessions(thu, thu)).first().title)
    }

    @Test fun clockText() {
        assertEquals(listOf("오전 12:00", "오전 9:05", "오후 12:30", "오후 3:00"), listOf(0, 545, 750, 900).map { it.clock() })
    }
}
