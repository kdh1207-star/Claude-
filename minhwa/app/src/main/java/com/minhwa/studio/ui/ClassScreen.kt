package com.minhwa.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import com.minhwa.studio.data.sessions
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 시간표 한 칸의 자세한 내용. [lessonId]가 들어 있는 칸을 보여 주고, 화실 이름 등을 직접 쓸 수 있다. */
@Composable
fun ClassScreen(app: App, date: LocalDate, lessonId: Long, onBack: () -> Unit, onStudent: (Long) -> Unit) {
    val dao = app.db.dao()
    val lessons by remember { dao.lessons() }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    val snackbar = remember { SnackbarHostState() }
    val focus = LocalFocusManager.current

    Screen("수업 정보", onBack, snackbar) { padding ->
        val all = lessons ?: return@Screen
        val block = layoutDay(all.sessions(date, date)).find { b -> b.sessions.any { it.lesson.id == lessonId } }
        if (block == null) {
            Empty("이 날짜에는 수업이 없어요.", Modifier.padding(padding))
            return@Screen
        }
        var name by rememberSaveable(block.name) { mutableStateOf(block.name) }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(date.spoken(), style = MaterialTheme.typography.titleLarge)
                Text(block.time(), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        name, { name = it }, Modifier.weight(1f), singleLine = true,
                        label = { Text("이름 (화실 이름 등)") }, placeholder = { Text(block.defaultTitle) },
                    )
                    Button(
                        {
                            val saved = name.trim()
                            name = saved
                            focus.clearFocus()
                            scope.launch {
                                dao.nameLessons(block.sessions.map { it.lesson.id }, saved)
                                snackbar.showSnackbar("저장했어요.")
                            }
                        },
                        Modifier.padding(top = 8.dp).heightIn(min = 54.dp),
                        enabled = name.trim() != block.name,
                    ) { Text("저장") }
                }
                Text(
                    if (block.sessions.any { it.lesson.weekly }) "매주 수업은 다른 주에도 이 이름으로 나와요. 비워 두면 수강생 이름이 나와요."
                    else "비워 두면 수강생 이름이 나와요.",
                    Modifier.fillMaxWidth().padding(start = 4.dp, top = 6.dp),
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            item { Text("수강생 ${block.students.size}명", Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.titleMedium) }
            items(block.sessions, key = { it.lesson.id }) { s ->
                SessionRow(s, s.student.name, { onStudent(s.student.id) }) {
                    scope.launch { dao.setSkipped(it.lesson.id, it.date, !it.skipped) }
                }
            }
        }
    }
}
