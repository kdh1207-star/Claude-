package com.minhwa.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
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
import com.minhwa.studio.data.PrepInfo
import com.minhwa.studio.data.PrepItem
import java.time.LocalDate
import kotlinx.coroutines.launch

/** 모든 수강생의 준비물을 날짜별로 모아 보여 준다. */
@Composable
fun PrepScreen(app: App, onStudent: (Long) -> Unit, onAdd: () -> Unit, tabs: @Composable () -> Unit) {
    val dao = app.db.dao()
    val preps by remember { dao.preps() }.collectAsStateWithLifecycle(null)
    val today = rememberToday()
    val scope = rememberMainScope()
    var showPast by rememberSaveable { mutableStateOf(false) }

    Screen(
        "준비물",
        bottomBar = {
            Column {
                ActionBar("준비물 추가", aboveTabs = true, onClick = onAdd)
                tabs()
            }
        },
    ) { padding ->
        val all = preps ?: return@Screen
        val (past, shown) = all.partition { it.item.date < today && it.item.done }
        fun LazyListScope.days(infos: List<PrepInfo>) = infos.groupBy { it.item.date }.forEach { (date, items) ->
            day(date, today, items, onStudent) { item, done -> scope.launch { dao.setPrepDone(item.id, done) } }
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (shown.isEmpty()) {
                item { Empty("준비할 것이 없어요.\n아래 '준비물 추가'를 눌러 적어 주세요.", Modifier.heightIn(min = 300.dp)) }
            }
            days(shown)
            if (past.isNotEmpty()) {
                item {
                    TextButton({ showPast = !showPast }) {
                        Text(if (showPast) "지난 완료 항목 숨기기" else "지난 완료 항목 ${past.size}개 보기")
                    }
                }
                if (showPast) days(past.reversed())
            }
        }
    }
}

private fun LazyListScope.day(
    date: LocalDate,
    today: LocalDate,
    infos: List<PrepInfo>,
    onStudent: (Long) -> Unit,
    onCheck: (PrepItem, Boolean) -> Unit,
) {
    // 같은 날짜가 챙길 것과 지난 완료 항목 양쪽에 나올 수 있어 키에 첫 항목 번호를 섞는다.
    item(key = "$date-${infos.first().item.id}") { PrepDateHeader(date, today, infos.map { it.item }) }
    items(infos.groupBy { it.student }.toList(), key = { (_, items) -> "card-${items.first().item.id}" }) { (student, items) ->
        PaperCard {
            Column(Modifier.padding(vertical = 8.dp)) {
                Row(
                    Modifier.fillMaxWidth().clickable { onStudent(student.id) }.padding(horizontal = 14.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Avatar(student, 34)
                    Text(student.name, style = MaterialTheme.typography.titleMedium)
                }
                items.forEach { info -> PrepRow(info.item, { onCheck(info.item, it) }) }
            }
        }
    }
}

@Composable
fun PrepDateHeader(date: LocalDate, today: LocalDate, items: List<PrepItem>) =
    Row(Modifier.fillMaxWidth().padding(end = 4.dp), verticalAlignment = Alignment.Bottom) {
        DateTitle(date, today, Modifier.weight(1f))
        val left = items.count { !it.done }
        val late = date < today && left > 0
        Text(
            if (left == 0) "다 챙겼어요" else (if (late) "날짜 지남 · " else "") + "${left}개 남음",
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
