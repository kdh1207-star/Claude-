package com.minhwa.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import com.minhwa.studio.data.sessions
import java.time.LocalDate
import kotlinx.coroutines.launch

/** 시간표 한 칸의 자세한 내용. [lessonId]가 들어 있는 칸을 보여 주고, 화실 이름 등을 직접 쓸 수 있다. */
@Composable
fun ClassScreen(app: App, date: LocalDate, lessonId: Long, onBack: () -> Unit, onStudent: (Long) -> Unit) {
    val dao = app.db.dao()
    val lessons by remember { dao.lessons() }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    val snackbar = remember { SnackbarHostState() }
    val focus = LocalFocusManager.current

    val all = lessons
    val block = all?.let { layoutDay(it.sessions(date, date)) }?.find { b -> b.sessions.any { it.lesson.id == lessonId } }
    var name by rememberSaveable(block?.name) { mutableStateOf(block?.name.orEmpty()) }

    Screen(
        "수업 정보", onBack, snackbar,
        bottomBar = {
            // 이름을 고쳤을 때만 나온다.
            if (block != null && name.trim() != block.name) {
                ActionBar("이름 저장", icon = null) {
                    val saved = name.trim()
                    name = saved
                    focus.clearFocus()
                    scope.launch {
                        dao.nameLessons(block.sessions.map { it.lesson.id }, saved)
                        snackbar.showSnackbar("저장했어요.")
                    }
                }
            }
        },
    ) { padding ->
        if (all == null) return@Screen
        if (block == null) {
            Empty("이 날짜에는 수업이 없어요.", Modifier.padding(padding))
            return@Screen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(date.spoken(), Modifier.padding(start = 4.dp), style = MaterialTheme.typography.titleLarge)
                Text(block.time(), Modifier.padding(start = 4.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("화실 이름 (선택)") }, placeholder = { Text("예: 인사동 화실") },
                )
                Text(
                    if (block.sessions.any { it.lesson.weekly }) "쓰면 시간표에 이 이름이 나와요. 매주 똑같이 적용돼요." else "쓰면 시간표에 이 이름이 나와요.",
                    Modifier.padding(start = 4.dp, top = 6.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { SectionTitle("수강생 ${block.students.size}명") }
            item {
                PaperCard {
                    block.sessions.forEach { s ->
                        SessionRow(s, s.student.name, Modifier.clickable { onStudent(s.student.id) }, { Avatar(s.student, 40) }) {
                            scope.launch { dao.setSkipped(it.lesson.id, it.date, !it.skipped) }
                        }
                    }
                }
            }
        }
    }
}
