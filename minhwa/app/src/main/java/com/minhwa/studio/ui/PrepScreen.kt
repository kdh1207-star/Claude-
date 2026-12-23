package com.minhwa.studio.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import com.minhwa.studio.data.PrepItem
import kotlinx.coroutines.launch
import java.time.LocalDate

/** 모든 수강생의 준비물을 날짜별로 모아 보여 준다. */
@Composable
fun PrepScreen(app: App, onStudent: (Long) -> Unit, onAdd: () -> Unit, tabs: @Composable () -> Unit) {
    val dao = app.db.dao()
    val preps by remember { dao.preps() }.collectAsStateWithLifecycle(null)
    val today = rememberToday()
    val scope = rememberMainScope()
    var showPast by rememberSaveable { mutableStateOf(false) }

    Screen("준비물", bottomBar = tabs, fab = { AddButton("준비물 추가", onAdd) }) { padding ->
        val all = preps ?: return@Screen
        val (past, shown) = all.partition { it.item.date < today && it.item.done }
        val dates = (if (showPast) all else shown).groupBy { it.item.date }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (past.isNotEmpty()) {
                item {
                    TextButton({ showPast = !showPast }) {
                        Text(if (showPast) "지난 완료 항목 숨기기" else "지난 완료 항목 ${past.size}개 보기")
                    }
                }
            }
            if (dates.isEmpty()) {
                item { Empty("준비할 것이 없어요.\n아래 '준비물 추가'를 눌러 적어 주세요.", Modifier.heightIn(min = 300.dp)) }
            }
            dates.forEach { (date, infos) ->
                item(key = "$date") { PrepDateHeader(date, today, infos.map { it.item }) }
                items(infos.groupBy { it.student }.toList(), key = { (s, _) -> "$date-${s.id}" }) { (student, items) ->
                    PaperCard({ onStudent(student.id) }) {
                        Column(Modifier.padding(vertical = 8.dp)) {
                            Text(student.name, Modifier.padding(horizontal = 18.dp, vertical = 4.dp), style = MaterialTheme.typography.titleMedium)
                            items.forEach { info ->
                                PrepRow(info.item, { scope.launch { dao.setPrepDone(info.item.id, it) } })
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PrepDateHeader(date: LocalDate, today: LocalDate, items: List<PrepItem>) =
    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.Bottom) {
        DateTitle(date, today, Modifier.weight(1f))
        val late = date < today && items.any { !it.done }
        Text(
            (if (late) "날짜 지남 · " else "") + "${items.count { it.done }}/${items.size}",
            color = if (late) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }

@Composable
fun PrepRow(item: PrepItem, onCheck: (Boolean) -> Unit, trailing: @Composable () -> Unit = {}) =
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).toggleable(item.done, role = Role.Checkbox, onValueChange = onCheck)
                .heightIn(min = 48.dp).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Checkbox(item.done, null)
            Text(
                item.text,
                color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                textDecoration = if (item.done) TextDecoration.LineThrough else null,
            )
        }
        trailing()
    }
