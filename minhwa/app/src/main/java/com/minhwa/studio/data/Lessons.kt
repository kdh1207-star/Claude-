package com.minhwa.studio.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.time.LocalDate

/** 수업 하나. [weekly]면 [date]부터 매주 같은 요일에 반복한다. 시각은 자정부터 센 분. */
@Entity(
    foreignKeys = [ForeignKey(Student::class, ["id"], ["studentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("studentId")],
)
data class Lesson(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val date: LocalDate,
    val start: Int,
    val end: Int,
    val weekly: Boolean,
    /** 매주 수업의 마지막 날. 없으면 계속. */
    val until: LocalDate? = null,
    /** 직접 쓴 이름. 화실 이름 등. 비어 있으면 수강생 이름을 보여 준다. */
    @ColumnInfo(defaultValue = "") val name: String = "",
)

/** 매주 수업 중 쉬는 날(휴강). */
@Entity(
    primaryKeys = ["lessonId", "date"],
    foreignKeys = [ForeignKey(Lesson::class, ["id"], ["lessonId"], onDelete = ForeignKey.CASCADE)],
)
data class LessonSkip(val lessonId: Long, val date: LocalDate)

data class LessonInfo(
    @Embedded val lesson: Lesson,
    @Relation(parentColumn = "studentId", entityColumn = "id") val student: Student,
    @Relation(parentColumn = "id", entityColumn = "lessonId") val skips: List<LessonSkip>,
)

/** 특정 날짜에 실제로 열리는 수업 한 번. */
data class Session(val lesson: Lesson, val student: Student, val date: LocalDate, val skipped: Boolean)

/** [from]부터 [to]까지(양 끝 포함) 열리는 수업을 시간순으로 돌려준다. */
fun List<LessonInfo>.sessions(from: LocalDate, to: LocalDate): List<Session> = flatMap { info ->
    val lesson = info.lesson
    val last = if (lesson.weekly) minOf(to, lesson.until ?: to) else minOf(to, lesson.date)
    val first = if (lesson.weekly && from > lesson.date) {
        from.plusDays(Math.floorMod(lesson.date.toEpochDay() - from.toEpochDay(), 7L))
    } else {
        lesson.date
    }
    val skipped = info.skips.map { it.date }.toSet()
    generateSequence(first) { it.plusWeeks(1) }
        .takeWhile { it <= last }
        .filter { it >= from }
        .map { Session(lesson, info.student, it, it in skipped) }
        .toList()
}.sortedWith(compareBy({ it.date }, { it.lesson.start }, { it.lesson.end }, { it.student.name }))

/** 준비할 것 하나. */
@Entity(
    foreignKeys = [ForeignKey(Student::class, ["id"], ["studentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index("studentId")],
)
data class PrepItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val studentId: Long,
    val date: LocalDate,
    val text: String,
    val done: Boolean = false,
)

data class PrepInfo(
    @Embedded val item: PrepItem,
    @Relation(parentColumn = "studentId", entityColumn = "id") val student: Student,
)
