package com.minhwa.studio.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.minhwa.studio.App
import com.minhwa.studio.data.Artwork
import com.minhwa.studio.data.ArtworkWithPhotos
import com.minhwa.studio.data.LessonInfo
import com.minhwa.studio.data.PrepItem
import com.minhwa.studio.data.Session
import com.minhwa.studio.data.sessions
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

private enum class Section(val label: String) { ART("작품"), LESSON("수업"), PREP("준비물") }

/** 작품 목록을 보여 주는 방식. */
private enum class ArtView(val label: String) { LARGE("크게"), GRID("2열"), LIST("목록") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StudentScreen(
    app: App,
    id: Long,
    onBack: () -> Unit,
    onForm: () -> Unit,
    onArtwork: (Long) -> Unit,
    onLesson: (Long) -> Unit,
) {
    val dao = app.db.dao()
    val item by remember(id) { dao.student(id) }.collectAsStateWithLifecycle(null)
    val artworks by remember(id) { dao.artworks(id) }.collectAsStateWithLifecycle(null)
    val allLessons by remember { dao.lessons() }.collectAsStateWithLifecycle(null)
    val allPreps by remember { dao.preps() }.collectAsStateWithLifecycle(null)
    val scope = rememberMainScope()
    val today = rememberToday()
    var section by rememberSaveable { mutableStateOf(Section.ART) }
    var artView by remember {
        val saved = app.uiPrefs.getString("artView", null)
        mutableStateOf(ArtView.entries.find { it.name == saved } ?: ArtView.LARGE)
    }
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
            val (label, action) = when (section) {
                Section.ART -> "작품 추가" to { onArtwork(0) }
                Section.LESSON -> "수업 추가" to { onLesson(0) }
                Section.PREP -> return@Screen
            }
            AddButton(label, action)
        },
    ) { padding ->
        val s = item?.student ?: return@Screen
        val works = artworks ?: return@Screen
        val lessons = allLessons?.filter { it.student.id == id } ?: return@Screen
        val preps = allPreps?.filter { it.student.id == id }?.map { it.item } ?: return@Screen
        val next = nextSession(lessons, today)
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(s.name, style = MaterialTheme.typography.headlineSmall)
                    Text("${s.startDate.pretty()} 시작", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                FormButton(item?.forms.orEmpty().isNotEmpty(), onForm)
            }
            if (next != null) {
                Text(
                    "다음 수업  ${next.date.spoken()} ${next.lesson.start.clock()}",
                    Modifier.padding(start = 20.dp, end = 20.dp, top = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
            PrimaryTabRow(section.ordinal, Modifier.padding(top = 8.dp), containerColor = MaterialTheme.colorScheme.background) {
                Section.entries.forEach {
                    Tab(section == it, { section = it }, text = { Text(it.label, style = MaterialTheme.typography.labelLarge) })
                }
            }
            if (section == Section.PREP) {
                PrepInput(next?.date ?: today) { text, date ->
                    scope.launch { dao.addPrep(PrepItem(studentId = id, date = date, text = text)) }
                }
            }
            LazyColumn(
                Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                when (section) {
                    Section.ART -> artworks(app, works, artView, {
                        artView = it
                        app.uiPrefs.edit { putString("artView", it.name) }
                    }, onArtwork)
                    Section.LESSON -> lessons(lessons, today, onLesson) {
                        scope.launch { dao.setSkipped(it.lesson.id, it.date, !it.skipped) }
                    }
                    Section.PREP -> preps(
                        preps, today,
                        onCheck = { p, done -> scope.launch { dao.setPrepDone(p.id, done) } },
                        onDelete = { scope.launch { dao.deletePrep(it.id) } },
                    )
                }
            }
        }
    }

    val s = item?.student ?: return
    if (editing) {
        StudentDialog("수강생 정보 수정", s.name, s.startDate, { editing = false }) { name, date ->
            editing = false
            scope.launch { dao.updateStudent(id, name, date) }
        }
    }
    if (deleting) {
        ConfirmDialog(
            title = "${s.name} 님을 삭제할까요?",
            text = "수강신청서, 작품 기록과 사진, 수업 일정, 준비물이 모두 지워지고 되돌릴 수 없어요.",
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

/** 아직 끝나지 않은 가장 가까운 수업. */
fun nextSession(lessons: List<LessonInfo>, today: LocalDate): Session? {
    val now = LocalTime.now().let { it.hour * 60 + it.minute }
    return lessons.sessions(today, today.plusYears(1))
        .firstOrNull { !it.skipped && (it.date > today || it.lesson.end > now) }
}

// ── 작품 ──────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
private fun LazyListScope.artworks(
    app: App,
    works: List<ArtworkWithPhotos>,
    view: ArtView,
    onView: (ArtView) -> Unit,
    onOpen: (Long) -> Unit,
) {
    item {
        Row(Modifier.padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("작품 ${works.size}점", Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            SingleChoiceSegmentedButtonRow {
                ArtView.entries.forEachIndexed { i, v ->
                    SegmentedButton(
                        view == v, { onView(v) }, SegmentedButtonDefaults.itemShape(i, ArtView.entries.size),
                        icon = {}, label = { Text(v.label, style = MaterialTheme.typography.bodyMedium, maxLines = 1) },
                    )
                }
            }
        }
    }
    if (works.isEmpty()) item { Empty("아직 등록된 작품이 없어요.", Modifier.height(200.dp)) }
    when (view) {
        ArtView.LARGE -> items(works, key = { it.artwork.id }) { ArtworkCard(app, it) { onOpen(it.artwork.id) } }
        ArtView.LIST -> items(works, key = { it.artwork.id }) { ArtworkRow(app, it) { onOpen(it.artwork.id) } }
        ArtView.GRID -> items(works.chunked(2), key = { it.first().artwork.id }) { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEach { w -> Box(Modifier.weight(1f)) { ArtworkTile(app, w) { onOpen(w.artwork.id) } } }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun ArtworkCard(app: App, item: ArtworkWithPhotos, onClick: () -> Unit) = PaperCard(onClick) {
    val art = item.artwork
    if (item.files.isNotEmpty()) Cover(app, item, Modifier.fillMaxWidth().aspectRatio(4f / 3))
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

@Composable
private fun ArtworkTile(app: App, item: ArtworkWithPhotos, onClick: () -> Unit) = PaperCard(onClick) {
    Cover(app, item, Modifier.fillMaxWidth().aspectRatio(1f))
    Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
        Text(item.artwork.title, style = MaterialTheme.typography.labelLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            item.artwork.shortPeriod(),
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
        )
    }
}

@Composable
private fun ArtworkRow(app: App, item: ArtworkWithPhotos, onClick: () -> Unit) = PaperCard(onClick) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Cover(app, item, Modifier.size(84.dp))
        Column(Modifier.padding(horizontal = 14.dp)) {
            Text(item.artwork.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.artwork.period(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Cover(app: App, item: ArtworkWithPhotos, modifier: Modifier) {
    val file = item.files.firstOrNull()
    if (file != null) {
        AsyncImage(app.photos.file(file), "${item.artwork.title} 사진", modifier, contentScale = ContentScale.Crop)
    } else {
        Box(modifier.background(MaterialTheme.colorScheme.surfaceContainer), contentAlignment = Alignment.Center) {
            Text("사진 없음", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

private fun Artwork.period(): String = when {
    endDate != null -> "${startDate?.pretty().orEmpty()} ~ ${endDate.pretty()}".trim()
    startDate != null -> "${startDate.pretty()} ~ 진행 중"
    else -> "날짜 미입력"
}

private fun Artwork.shortPeriod(): String = when {
    endDate != null -> "${endDate.pretty()} 완성"
    startDate != null -> "진행 중"
    else -> "날짜 미입력"
}

// ── 수업 ──────────────────────────────────────────

private fun LazyListScope.lessons(
    lessons: List<LessonInfo>,
    today: LocalDate,
    onOpen: (Long) -> Unit,
    onToggleSkip: (Session) -> Unit,
) {
    val active = lessons.map { it.lesson }.filter { (if (it.weekly) it.until ?: LocalDate.MAX else it.date) >= today }
    if (active.isEmpty()) {
        item { Empty("예정된 수업이 없어요.\n아래 '수업 추가'로 시간을 정해 주세요.", Modifier.height(200.dp)) }
        return
    }
    item { Text("수업 시간", Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.titleMedium) }
    items(active.sortedWith(compareBy({ !it.weekly }, { it.date }, { it.start })), key = { "lesson${it.id}" }) { l ->
        PaperCard({ onOpen(l.id) }) {
            Column(Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                Text(
                    if (l.weekly) "매주 ${l.date.weekday()}요일" else l.date.spoken(),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(l.time())
                if (l.name.isNotBlank()) Text(l.name, color = MaterialTheme.colorScheme.secondary)
                val note = when {
                    l.weekly && l.date > today -> "${l.date.pretty()}부터"
                    l.until != null -> "${l.until.pretty()}까지"
                    else -> null
                }
                if (note != null) Text(note, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    val upcoming = lessons.sessions(today, today.plusWeeks(5)).take(8)
    if (upcoming.isEmpty()) return
    item { Text("다가오는 날짜", Modifier.padding(start = 4.dp, top = 8.dp), style = MaterialTheme.typography.titleMedium) }
    items(upcoming, key = { "session${it.lesson.id}-${it.date}" }) { SessionRow(it, it.date.spoken(), onToggleSkip = onToggleSkip) }
}

// ── 준비물 ─────────────────────────────────────────

@Composable
private fun PrepInput(defaultDate: LocalDate, onAdd: (String, LocalDate) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable(defaultDate) { mutableStateOf(defaultDate) }
    Column(Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        OutlinedTextField(
            text, { text = it }, Modifier.fillMaxWidth(),
            label = { Text("준비할 것") }, placeholder = { Text("예: 모란도 도안, 붓") }, singleLine = true,
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            DateField("언제까지", date, { it?.let { d -> date = d } }, Modifier.weight(1f), clearable = false)
            Button(
                {
                    onAdd(text.trim(), date)
                    text = ""
                },
                Modifier.padding(top = 8.dp).heightIn(min = 54.dp),
                enabled = text.isNotBlank(),
            ) { Text("추가") }
        }
    }
}

private fun LazyListScope.preps(
    preps: List<PrepItem>,
    today: LocalDate,
    onCheck: (PrepItem, Boolean) -> Unit,
    onDelete: (PrepItem) -> Unit,
) {
    // 지난 날짜는 아직 안 챙긴 것만 남긴다.
    val shown = preps.filter { it.date >= today || !it.done }
    if (shown.isEmpty()) item { Empty("준비할 것이 없어요.", Modifier.height(160.dp)) }
    shown.groupBy { it.date }.forEach { (date, items) ->
        item(key = "date$date") { PrepDateHeader(date, today, items) }
        items(items, key = { "prep${it.id}" }) { p ->
            PrepRow(p, { onCheck(p, it) }) {
                IconButton({ onDelete(p) }) {
                    Icon(Icons.Default.Close, "${p.text} 지우기", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
