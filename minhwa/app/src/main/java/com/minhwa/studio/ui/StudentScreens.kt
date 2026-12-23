package com.minhwa.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import com.minhwa.studio.data.Student
import com.minhwa.studio.data.StudentWithForms
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun StudentListScreen(app: App, onStudent: (Long) -> Unit, onForm: (Long) -> Unit, tabs: @Composable () -> Unit) {
    val dao = app.db.dao()
    val students by remember { dao.students() }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    var adding by rememberSaveable { mutableStateOf(false) }

    Screen(
        title = "민화교실",
        bottomBar = tabs,
        fab = {
            ExtendedFloatingActionButton(
                onClick = { adding = true },
                icon = { Icon(Icons.Default.Add, "수강생 등록") },
                text = { Text("수강생 등록") },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        val list = students ?: return@Screen
        if (list.isEmpty()) {
            Empty("아직 등록된 수강생이 없어요.\n아래 '수강생 등록'을 눌러 시작하세요.", Modifier.padding(padding))
            return@Screen
        }
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item { Text("수강생 ${list.size}명", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            items(list, key = { it.student.id }) { s ->
                StudentRow(s, { onStudent(s.student.id) }, { onForm(s.student.id) })
            }
        }
    }

    if (adding) {
        StudentDialog("수강생 등록", "", LocalDate.now(), { adding = false }) { name, date ->
            adding = false
            scope.launch { dao.addStudent(Student(name = name, startDate = date)) }
        }
    }
}

@Composable
private fun StudentRow(item: StudentWithForms, onOpen: () -> Unit, onForm: () -> Unit) = PaperCard(onOpen) {
    Row(Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(item.student.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "${item.student.startDate.pretty()} 시작",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        FormButton(item.forms.isNotEmpty(), onForm)
    }
}

/** 신청서를 이미 등록했으면 채워진 버튼, 아직이면 테두리 버튼. */
@Composable
fun FormButton(registered: Boolean, onClick: () -> Unit) {
    val padding = PaddingValues(horizontal = 14.dp)
    val modifier = Modifier.heightIn(min = 48.dp)
    if (registered) Button(onClick, modifier, contentPadding = padding) { Text("수강신청서") }
    else OutlinedButton(onClick, modifier, contentPadding = padding) { Text("신청서 등록") }
}

@Composable
fun StudentDialog(
    title: String,
    initialName: String,
    initialDate: LocalDate,
    onDismiss: () -> Unit,
    onSave: (String, LocalDate) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf(initialName) }
    var date by rememberSaveable { mutableStateOf(initialDate) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), label = { Text("이름 (실명)") }, singleLine = true)
                DateField("수강 시작일", date, { it?.let { d -> date = d } }, clearable = false)
            }
        },
        confirmButton = {
            TextButton({ onSave(name.trim(), date) }, enabled = name.isNotBlank()) { Text("저장") }
        },
        dismissButton = { TextButton(onDismiss) { Text("취소") } },
    )
}

@Composable
fun PaperCard(onClick: () -> Unit, content: @Composable () -> Unit) = Card(
    Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = CardDefaults.outlinedCardBorder(),
) { Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) { content() } }

@Composable
fun Empty(text: String, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
