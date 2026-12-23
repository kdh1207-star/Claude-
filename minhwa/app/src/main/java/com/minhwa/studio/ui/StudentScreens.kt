package com.minhwa.studio.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.minhwa.studio.App
import com.minhwa.studio.data.Artwork
import com.minhwa.studio.data.ArtworkWithPhotos
import com.minhwa.studio.data.Student
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun StudentListScreen(app: App, onStudent: (Long) -> Unit, onForm: (Long) -> Unit, onSettings: () -> Unit) {
    val dao = app.db.dao()
    val students by remember { dao.students() }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    var adding by rememberSaveable { mutableStateOf(false) }

    Screen(
        title = "민화교실",
        actions = { IconButton(onSettings) { Icon(Icons.Default.Settings, "설정") } },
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
            items(list, key = { it.id }) { s -> StudentRow(s, { onStudent(s.id) }, { onForm(s.id) }) }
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
private fun StudentRow(student: Student, onOpen: () -> Unit, onForm: () -> Unit) = PaperCard(onOpen) {
    Row(Modifier.padding(start = 18.dp, end = 12.dp, top = 14.dp, bottom = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(student.name, style = MaterialTheme.typography.titleMedium)
            Text(
                "${student.startDate.pretty()} 시작",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(8.dp))
        FormButton(student, onForm)
    }
}

/** 신청서를 이미 작성했으면 채워진 버튼, 아직이면 테두리 버튼. */
@Composable
private fun FormButton(student: Student, onClick: () -> Unit) {
    val padding = PaddingValues(horizontal = 14.dp)
    val modifier = Modifier.heightIn(min = 48.dp)
    if (student.hasForm) Button(onClick, modifier, contentPadding = padding) { Text("수강신청서") }
    else OutlinedButton(onClick, modifier, contentPadding = padding) { Text("신청서 작성") }
}

@Composable
private fun StudentDialog(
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
fun StudentScreen(app: App, id: Long, onBack: () -> Unit, onForm: () -> Unit, onArtwork: (Long) -> Unit) {
    val dao = app.db.dao()
    val student by remember(id) { dao.student(id) }.collectAsStateWithLifecycle(null)
    val artworks by remember(id) { dao.artworks(id) }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }

    Screen(
        title = "",
        onBack = onBack,
        actions = {
            IconButton({ editing = true }) { Icon(Icons.Default.Edit, "이름·시작일 수정") }
            IconButton({ deleting = true }) { Icon(Icons.Default.Delete, "수강생 삭제") }
        },
        fab = {
            ExtendedFloatingActionButton(
                onClick = { onArtwork(0) },
                icon = { Icon(Icons.Default.Add, "작품 추가") },
                text = { Text("작품 추가") },
                containerColor = MaterialTheme.colorScheme.primary,
            )
        },
    ) { padding ->
        val s = student ?: return@Screen
        val works = artworks ?: return@Screen
        LazyColumn(
            Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name, style = MaterialTheme.typography.headlineSmall)
                        Text("${s.startDate.pretty()} 시작", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    FormButton(s, onForm)
                }
                Spacer(Modifier.height(16.dp))
                Text("작품 ${works.size}점", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium)
            }
            if (works.isEmpty()) item { Empty("아직 등록된 작품이 없어요.", Modifier.height(200.dp)) }
            items(works, key = { it.artwork.id }) { w -> ArtworkCard(app, w) { onArtwork(w.artwork.id) } }
        }
    }

    val s = student ?: return
    if (editing) {
        StudentDialog("수강생 정보 수정", s.name, s.startDate, { editing = false }) { name, date ->
            editing = false
            scope.launch { dao.updateStudent(id, name, date) }
        }
    }
    if (deleting) {
        ConfirmDialog(
            title = "${s.name} 님을 삭제할까요?",
            text = "수강신청서와 작품 기록, 사진이 모두 지워지고 되돌릴 수 없어요.",
            confirm = "삭제",
            onConfirm = {
                deleting = false
                scope.launch {
                    dao.deleteStudent(id)
                    onBack()
                }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
private fun ArtworkCard(app: App, item: ArtworkWithPhotos, onClick: () -> Unit) = PaperCard(onClick) {
    val art = item.artwork
    item.files.firstOrNull()?.let {
        AsyncImage(
            app.photos.file(it), "${art.title} 사진",
            Modifier.fillMaxWidth().aspectRatio(4f / 3),
            contentScale = ContentScale.Crop,
        )
    }
    Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
        Text(art.title, style = MaterialTheme.typography.titleMedium)
        val extra = if (item.files.size > 1) " · 사진 ${item.files.size}장" else ""
        Text(art.period() + extra, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (art.memo.isNotBlank()) {
            Text(
                art.memo, Modifier.padding(top = 6.dp),
                style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

fun Artwork.period(): String = when {
    endDate != null -> "${startDate?.pretty().orEmpty()} ~ ${endDate.pretty()}".trim()
    startDate != null -> "${startDate.pretty()} ~ 진행 중"
    else -> "날짜 미입력"
}

@Composable
private fun PaperCard(onClick: () -> Unit, content: @Composable () -> Unit) = Card(
    Modifier.fillMaxWidth(),
    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
    border = CardDefaults.outlinedCardBorder(),
) { Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) { content() } }

@Composable
private fun Empty(text: String, modifier: Modifier = Modifier) =
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
