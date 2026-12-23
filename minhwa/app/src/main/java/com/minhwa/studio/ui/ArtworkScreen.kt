package com.minhwa.studio.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.minhwa.studio.App
import com.minhwa.studio.data.Artwork
import com.minhwa.studio.data.ArtworkWithPhotos
import kotlinx.coroutines.launch
import java.time.LocalDate

/** [artworkId]가 0이면 새 작품. */
@Composable
fun ArtworkScreen(app: App, studentId: Long, artworkId: Long, onBack: () -> Unit) {
    var loaded by remember { mutableStateOf<ArtworkWithPhotos?>(null) }
    LaunchedEffect(artworkId) {
        loaded = if (artworkId == 0L) ArtworkWithPhotos(Artwork(0, studentId, "", LocalDate.now(), null, ""), emptyList())
        else app.db.dao().artwork(artworkId)
    }
    loaded?.let { ArtworkEditor(app, it, onBack) }
}

@Composable
private fun ArtworkEditor(app: App, original: ArtworkWithPhotos, onBack: () -> Unit) {
    val art = original.artwork
    val isNew = art.id == 0L
    var title by rememberSaveable { mutableStateOf(art.title) }
    var start by rememberSaveable { mutableStateOf(art.startDate) }
    var end by rememberSaveable { mutableStateOf(art.endDate) }
    var memo by rememberSaveable { mutableStateOf(art.memo) }
    var files by rememberSaveable { mutableStateOf(ArrayList(original.files)) }
    var viewing by rememberSaveable { mutableStateOf<String?>(null) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val scope = rememberMainScope()
    val snackbar = remember { SnackbarHostState() }
    val picker = rememberPhotoPicker(app, { scope.launch { snackbar.showSnackbar(it) } }) { files = ArrayList(files + it) }

    val edited = art.copy(title = title.trim(), startDate = start, endDate = end, memo = memo.trim())
    val dirty = edited != art || files != original.files
    val badDates = start?.let { s -> end?.isBefore(s) } == true
    val back = { if (dirty) leaving = true else onBack() }
    BackHandler(dirty) { leaving = true }

    Screen(
        title = if (isNew) "작품 추가" else "작품 정보",
        onBack = back,
        snackbar = snackbar,
        actions = { if (!isNew) IconButton({ deleting = true }) { Icon(Icons.Default.Delete, "작품 삭제") } },
        bottomBar = {
            SaveBar(enabled = dirty && !badDates && !saving) {
                saving = true
                scope.launch {
                    app.db.dao().saveArtwork(edited.copy(title = edited.title.ifEmpty { "제목 없음" }), files)
                    onBack()
                }
            }
        },
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (files.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(files, key = { it }) { name ->
                        Box {
                            AsyncImage(
                                app.photos.file(name), "작품 사진",
                                Modifier.size(200.dp).clip(RoundedCornerShape(12.dp)).clickable { viewing = name },
                                contentScale = ContentScale.Crop,
                            )
                            FilledIconButton(
                                { files = ArrayList(files - name) },
                                Modifier.align(Alignment.TopEnd).padding(4.dp),
                                shape = CircleShape,
                                colors = IconButtonDefaults.filledIconButtonColors(Color.Black.copy(alpha = .55f), Color.White),
                            ) { Icon(Icons.Default.Close, "사진 빼기") }
                        }
                    }
                }
            }
            PhotoButtons(picker)
            OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("작품 이름") }, singleLine = true)
            DateField("시작한 날", start, { start = it })
            DateField("끝낸 날", end, { end = it }, error = if (badDates) "시작한 날보다 빨라요." else null)
            OutlinedTextField(memo, { memo = it }, Modifier.fillMaxWidth(), label = { Text("비고 (메모)") }, minLines = 3)
        }
    }

    viewing?.let { PhotoViewer(app, it) { viewing = null } }
    if (leaving) LeaveDialog(onLeave = { leaving = false; onBack() }, onStay = { leaving = false })
    if (deleting) {
        ConfirmDialog(
            "이 작품을 삭제할까요?", "사진과 메모도 함께 지워지고 되돌릴 수 없어요.", "삭제",
            onConfirm = {
                deleting = false
                scope.launch {
                    app.db.dao().deleteArtwork(art.id)
                    onBack()
                }
            },
            onDismiss = { deleting = false },
        )
    }
}

@Composable
fun PhotoButtons(picker: PhotoPicker, enabled: Boolean = true) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    val modifier = Modifier.weight(1f).heightIn(min = 52.dp)
    OutlinedButton(picker.camera, modifier, enabled) { Text("사진 찍기") }
    OutlinedButton(picker.gallery, modifier, enabled) { Text("앨범에서 선택") }
}

@Composable
fun SaveBar(enabled: Boolean, onSave: () -> Unit) = Surface {
    Button(
        onSave,
        Modifier.fillMaxWidth().navigationBarsPadding().imePadding()
            .padding(horizontal = 16.dp, vertical = 10.dp).heightIn(min = 54.dp),
        enabled = enabled,
    ) { Text("저장") }
}

@Composable
fun LeaveDialog(onLeave: () -> Unit, onStay: () -> Unit) = ConfirmDialog(
    "저장하지 않고 나갈까요?", "바꾼 내용이 사라져요.", "나가기",
    onConfirm = onLeave, onDismiss = onStay, dismiss = "계속 작성",
)
