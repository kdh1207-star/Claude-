package com.minhwa.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.minhwa.studio.App
import com.minhwa.studio.data.Lesson
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

fun Lesson.time() = "${start.clock()} ~ ${end.clock()}"

/** [lessonId]가 0이면 새 수업. [studentId]도 0이면 수강생부터 고른다. */
@Composable
fun LessonScreen(app: App, studentId: Long, lessonId: Long, onBack: () -> Unit) {
    var loaded by remember { mutableStateOf<Lesson?>(null) }
    LaunchedEffect(lessonId) {
        val dao = app.db.dao()
        loaded = if (lessonId != 0L) dao.lesson(lessonId) else {
            // 아직 시작 전인 수강생이면 수강 시작일부터.
            val first = maxOf(LocalDate.now(), dao.student(studentId).first()?.student?.startDate ?: LocalDate.now())
            Lesson(0, studentId, first, 14 * 60, 16 * 60, weekly = true)
        }
    }
    loaded?.let { LessonEditor(app, it, onBack) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LessonEditor(app: App, original: Lesson, onBack: () -> Unit) {
    val isNew = original.id == 0L
    var studentId by rememberSaveable { mutableLongStateOf(original.studentId) }
    var weekly by rememberSaveable { mutableStateOf(original.weekly) }
    var date by rememberSaveable { mutableStateOf(original.date) }
    var start by rememberSaveable { mutableIntStateOf(original.start) }
    var end by rememberSaveable { mutableIntStateOf(original.end) }
    var until by rememberSaveable { mutableStateOf(original.until) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberMainScope()

    val edited = original.copy(studentId = studentId, weekly = weekly, date = date, start = start, end = end, until = until.takeIf { weekly })
    val dirty = edited != original
    val badTime = end <= start
    val badUntil = edited.until?.isBefore(date) == true
    BackHandler(dirty) { leaving = true }

    Screen(
        title = if (isNew) "수업 추가" else "수업 시간 수정",
        onBack = { if (dirty) leaving = true else onBack() },
        actions = { if (!isNew) IconButton({ deleting = true }) { Icon(Icons.Default.Delete, "수업 삭제") } },
        bottomBar = {
            SaveBar(enabled = (dirty || isNew) && !badTime && !badUntil && studentId != 0L && !saving) {
                saving = true
                scope.launch {
                    app.db.dao().saveLesson(edited)
                    onBack()
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (original.studentId == 0L) StudentField(app, studentId) { studentId = it }
            SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                listOf(true to "매주 반복", false to "한 번만").forEachIndexed { i, (value, label) ->
                    SegmentedButton(weekly == value, { weekly = value }, SegmentedButtonDefaults.itemShape(i, 2)) { Text(label) }
                }
            }
            DateField(if (weekly) "첫 수업 날짜" else "수업 날짜", date, { it?.let { d -> date = d } }, clearable = false)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeField("시작", start, {
                    // 시작 시각을 옮기면 수업 길이를 유지한다.
                    end = (it + (end - start).coerceAtLeast(30)).coerceAtMost(23 * 60 + 59)
                    start = it
                }, Modifier.weight(1f))
                TimeField("끝", end, { end = it }, Modifier.weight(1f), if (badTime) "시작보다 늦어야 해요." else null)
            }
            if (weekly) {
                DateField("마지막 날짜 (선택)", until, { until = it }, error = if (badUntil) "첫 수업보다 빨라요." else null)
            }
            Text(
                (if (weekly) "매주 ${date.weekday()}요일" else date.spoken()) + " ${edited.time()}",
                Modifier.padding(horizontal = 4.dp),
            )
        }
    }

    if (leaving) LeaveDialog(onLeave = { leaving = false; onBack() }, onStay = { leaving = false })
    if (deleting) {
        ConfirmDialog(
            "이 수업을 삭제할까요?",
            if (original.weekly) "지난 날짜를 포함해 시간표에서 모두 사라져요. 수업이 끝난 거라면 삭제 대신 '마지막 날짜'를 정해 주세요."
            else "시간표에서 사라져요.",
            "삭제",
            onConfirm = {
                deleting = false
                scope.launch {
                    app.db.dao().deleteLesson(original.id)
                    onBack()
                }
            },
            onDismiss = { deleting = false },
        )
    }
}
