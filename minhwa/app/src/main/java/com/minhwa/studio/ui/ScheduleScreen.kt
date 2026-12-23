package com.minhwa.studio.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.minhwa.studio.App
import com.minhwa.studio.data.Session
import com.minhwa.studio.data.sessions
import java.time.LocalDate

private val HOUR = 74.dp
private val HOURS_WIDTH = 30.dp

/** 같은 날 시간이 겹치는 수업을 한 칸으로 묶은 것. */
internal data class Block(val sessions: List<Session>) {
    val start = sessions.minOf { it.lesson.start }
    val end = sessions.maxOf { it.lesson.end }
    val off = sessions.all { it.skipped }

    /** 오늘 오는 수강생. 모두 휴강이면 원래 오기로 한 수강생. */
    val students = sessions.filter { off || !it.skipped }.map { it.student }.distinct()

    /** 직접 쓴 이름. */
    val name = sessions.map { it.lesson.name }.filter { it.isNotBlank() }.distinct().joinToString(" · ")
    val defaultTitle = students.first().name + if (students.size > 1) " 외\u00a0${students.size - 1}명" else ""
    val title = name.ifEmpty { defaultTitle }

    fun time() = "${start.clock()} ~ ${end.clock()}"
}

internal fun layoutDay(sessions: List<Session>): List<Block> {
    val groups = mutableListOf<MutableList<Session>>()
    var end = 0
    for (s in sessions.sortedBy { it.lesson.start }) {
        if (groups.isEmpty() || s.lesson.start >= end) groups += mutableListOf<Session>()
        groups.last() += s
        end = if (groups.last().size == 1) s.lesson.end else maxOf(end, s.lesson.end)
    }
    return groups.map(::Block)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleScreen(app: App, onOpen: (Session) -> Unit, onAdd: () -> Unit, tabs: @Composable () -> Unit) {
    val dao = app.db.dao()
    val lessons by remember { dao.lessons() }.collectAsStateWithLifecycle(null)
    val today = rememberToday()
    var asList by rememberSaveable { mutableStateOf(false) }
    var week by rememberSaveable { mutableIntStateOf(0) }

    Screen(
        title = "수업 일정",
        bottomBar = {
            Column {
                val hint = if (lessons.isNullOrEmpty()) null else "수업을 누르면 화실 이름을 쓰거나 휴강할 수 있어요"
                ActionBar("수업 추가", aboveTabs = true, hint = hint, onClick = onAdd)
                tabs()
            }
        },
        actions = {
            SingleChoiceSegmentedButtonRow(Modifier.padding(end = 12.dp).width(176.dp)) {
                listOf("시간표", "목록").forEachIndexed { i, label ->
                    SegmentedButton(asList == (i == 1), { asList = i == 1 }, SegmentedButtonDefaults.itemShape(i, 2), icon = {}) {
                        Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1, softWrap = false)
                    }
                }
            }
        },
    ) { padding ->
        val all = lessons ?: return@Screen
        if (asList) {
            val upcoming = all.sessions(today, today.plusWeeks(4)).groupBy { it.date }
            if (upcoming.isEmpty()) {
                Empty("앞으로 4주 동안 수업이 없어요.\n아래 '수업 추가'로 시간을 정해 주세요.", Modifier.padding(padding))
                return@Screen
            }
            LazyColumn(
                Modifier.fillMaxSize().padding(padding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                upcoming.forEach { (date, sessions) ->
                    item(key = "$date") { DateTitle(date, today) }
                    items(layoutDay(sessions), key = { "${it.sessions.first().lesson.id}-$date" }) { b ->
                        BlockRow(b) { onOpen(b.sessions.first()) }
                    }
                }
            }
            return@Screen
        }

        val monday = today.minusDays(today.dayOfWeek.value - 1L).plusWeeks(week.toLong())
        val sessions = all.sessions(monday, monday.plusDays(6))
        Column(Modifier.fillMaxSize().padding(padding)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                IconButton({ week-- }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "지난주") }
                val sunday = monday.plusDays(6)
                Text(
                    "${monday.monthValue}월 ${monday.dayOfMonth}일 ~ ${sunday.monthValue}월 ${sunday.dayOfMonth}일",
                    Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center,
                )
                if (week != 0) TextButton({ week = 0 }) { Text("이번 주") }
                IconButton({ week++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "다음 주") }
            }
            Timetable(monday, today, sessions) { onOpen(it.sessions.first()) }
        }
    }
}

@Composable
private fun Timetable(monday: LocalDate, today: LocalDate, sessions: List<Session>, onOpen: (Block) -> Unit) {
    // 주말은 수업이 있을 때만 보인다. 토요일이 비어도 일요일 수업이 있으면 함께 보인다.
    val dayCount = maxOf(5, sessions.maxOfOrNull { it.date.dayOfWeek.value } ?: 5)
    val days = (0 until dayCount).map { monday.plusDays(it.toLong()) }
    val firstHour = minOf(10, sessions.minOfOrNull { it.lesson.start / 60 } ?: 10)
    val lastHour = maxOf(18, sessions.maxOfOrNull { (it.lesson.end + 59) / 60 } ?: 18)
    val line = MaterialTheme.colorScheme.outlineVariant

    Column(Modifier.fillMaxSize().padding(start = 12.dp, end = 12.dp).clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(end = 6.dp)) {
        Row(Modifier.padding(vertical = 6.dp)) {
            Spacer(Modifier.width(HOURS_WIDTH))
            days.forEach { day ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(day.weekday(), style = MaterialTheme.typography.bodySmall, color = day.color())
                    Box(
                        Modifier.size(30.dp).clip(CircleShape)
                            .background(if (day == today) MaterialTheme.colorScheme.primary else Color.Transparent),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            "${day.dayOfMonth}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (day == today) MaterialTheme.colorScheme.onPrimary else day.color(),
                        )
                    }
                }
            }
        }
        Box(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            Column {
                for (hour in firstHour until lastHour) {
                    Row(Modifier.height(HOUR)) {
                        Text(
                            "${(hour + 11) % 12 + 1}", Modifier.width(HOURS_WIDTH).padding(end = 6.dp, top = 2.dp),
                            style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.End,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        HorizontalDivider(Modifier.weight(1f), color = line)
                    }
                }
            }
            Row(Modifier.padding(start = HOURS_WIDTH)) {
                days.forEach { day ->
                    BoxWithConstraints(Modifier.weight(1f).height(HOUR * (lastHour - firstHour))) {
                        layoutDay(sessions.filter { it.date == day }).forEach { b ->
                            BlockView(
                                b,
                                Modifier.offset(0.dp, HOUR * ((b.start - firstHour * 60) / 60f))
                                    .size(maxWidth, HOUR * ((b.end - b.start) / 60f)),
                            ) { onOpen(b) }
                        }
                    }
                }
            }
            if (sessions.isEmpty()) {
                Text(
                    "이 주에는 수업이 없어요.",
                    Modifier.align(Alignment.TopCenter).padding(top = HOUR * 2)
                        .background(MaterialTheme.colorScheme.surfaceContainerLowest).padding(12.dp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun BlockView(block: Block, modifier: Modifier, onClick: () -> Unit) {
    // 이름을 쓴 수업은 이름마다, 아니면 수강생마다 같은 색.
    val key = if (block.name.isEmpty()) block.students.first().id.toInt() else block.name.hashCode()
    val color = if (block.off) MaterialTheme.colorScheme.surfaceContainerHighest else pigment(key)
    Column(
        modifier.padding(1.dp).clip(RoundedCornerShape(6.dp)).background(color).clickable(onClick = onClick).padding(4.dp),
    ) {
        Text(
            block.title, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Bold,
            maxLines = if (block.end - block.start >= 90) 3 else 2, overflow = TextOverflow.Ellipsis, textDecoration = block.decoration(),
        )
        Text("${block.start.shortClock()}~\n${block.end.shortClock()}", fontSize = 12.sp, lineHeight = 15.sp)
        if (block.off) Text("휴강", fontSize = 12.sp, lineHeight = 15.sp, color = MaterialTheme.colorScheme.error)
    }
}

/** 목록에서 한 칸. 이름만으로 누가 오는지 알 수 없으면 수강생 이름을 모두 적는다. */
@Composable
private fun BlockRow(block: Block, onClick: () -> Unit) = PaperCard(onClick) {
    Row(Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(block.title, style = MaterialTheme.typography.titleMedium, textDecoration = block.decoration())
            Text(block.time(), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (block.title != block.students.first().name) {
                Text(block.students.joinToString(", ") { it.name }, style = MaterialTheme.typography.bodyMedium)
            }
        }
        if (block.off) Text("휴강", color = MaterialTheme.colorScheme.error)
    }
}

private fun Block.decoration() = if (off) TextDecoration.LineThrough else null

@Composable
private fun LocalDate.color() = when (dayOfWeek.value) {
    6 -> MaterialTheme.colorScheme.primary
    7 -> MaterialTheme.colorScheme.error
    else -> MaterialTheme.colorScheme.onSurface
}

private fun Session.decoration() = if (skipped) TextDecoration.LineThrough else null

@Composable
fun DateTitle(date: LocalDate, today: LocalDate, modifier: Modifier = Modifier) = Row(
    modifier.padding(start = 4.dp, top = 8.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Text(date.spoken(), style = MaterialTheme.typography.titleMedium)
    val near = when (date) {
        today -> "오늘"
        today.plusDays(1) -> "내일"
        else -> null
    }
    if (near != null) Text(near, Modifier.padding(start = 8.dp), color = MaterialTheme.colorScheme.tertiary, fontWeight = FontWeight.Bold)
}

/** 수업 한 번을 한 줄로. 카드 안에 여러 줄을 넣어 쓴다. */
@Composable
fun SessionRow(
    session: Session,
    title: String,
    modifier: Modifier = Modifier,
    leading: @Composable () -> Unit = {},
    onToggleSkip: (Session) -> Unit,
) = Row(
    modifier.padding(start = 18.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    leading()
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, textDecoration = session.decoration())
        Text(session.lesson.time(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    SkipButton(session, onToggleSkip)
}

/** 매주 수업에서 이 날 하루만 쉬게 하거나 되돌린다. */
@Composable
private fun SkipButton(session: Session, onToggle: (Session) -> Unit) {
    if (!session.lesson.weekly) return
    TextButton({ onToggle(session) }) {
        Text(
            if (session.skipped) "휴강 취소" else "휴강하기",
            color = if (session.skipped) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
