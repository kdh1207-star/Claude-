package com.minhwa.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import com.minhwa.studio.data.PrepItem
import java.time.LocalDate
import kotlinx.coroutines.launch

/** 준비물 추가. [forStudent]가 0이면 수강생부터 고른다. */
@Composable
fun PrepAddScreen(app: App, forStudent: Long, onBack: () -> Unit) {
    val dao = app.db.dao()
    val lessons by remember { dao.lessons() }.collectAsStateWithLifecycle(emptyList())
    val today = rememberToday()
    val scope = rememberMainScope()
    var studentId by rememberSaveable { mutableLongStateOf(forStudent) }
    var text by rememberSaveable { mutableStateOf("") }
    var pickedDate by rememberSaveable { mutableStateOf<LocalDate?>(null) }
    var saving by remember { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    // 날짜를 직접 고르기 전에는 그 수강생의 다음 수업 날에 맞춘다.
    val date = pickedDate ?: nextSession(lessons.filter { it.student.id == studentId }, today)?.date ?: today
    BackHandler(text.isNotBlank()) { leaving = true }

    Screen(
        "준비물 추가",
        onBack = { if (text.isNotBlank()) leaving = true else onBack() },
        bottomBar = {
            SaveBar(studentId != 0L && text.isNotBlank() && !saving) {
                saving = true
                scope.launch {
                    dao.addPrep(PrepItem(studentId = studentId, date = date, text = text.trim()))
                    onBack()
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (forStudent == 0L) StudentField(app, studentId) { studentId = it }
            OutlinedTextField(
                text, { text = it }, Modifier.fillMaxWidth(),
                label = { Text("준비할 것") }, placeholder = { Text("예: 모란도 도안, 붓") }, singleLine = true,
            )
            DateField("언제까지", date, { it?.let { d -> pickedDate = d } }, clearable = false)
        }
    }
    if (leaving) LeaveDialog(onLeave = { leaving = false; onBack() }, onStay = { leaving = false })
}

/** 누르면 수강생 목록에서 한 명을 고르는 칸. */
@Composable
fun StudentField(app: App, id: Long, onPick: (Long) -> Unit) {
    val loaded by remember { app.db.dao().students() }.collectAsStateWithLifecycle(null)
    val students = loaded.orEmpty().map { it.student }.sortedBy { it.name }
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField("수강생", students.find { it.id == id }?.name ?: "눌러서 고르기", { open = true }, Modifier, null)
    if (!open) return
    AlertDialog(
        onDismissRequest = { open = false },
        title = { Text("누구 것인가요?") },
        text = {
            if (students.isEmpty()) Text("등록된 수강생이 없어요. 수강생 관리 탭에서 먼저 등록해 주세요.")
            LazyColumn {
                items(students, key = { it.id }) { s ->
                    Column(Modifier.fillMaxWidth().clickable { onPick(s.id); open = false }.padding(vertical = 10.dp)) {
                        Text(s.name, style = MaterialTheme.typography.titleMedium)
                        Text("${s.startDate.pretty()} 시작", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = { TextButton({ open = false }) { Text("닫기") } },
    )
}
