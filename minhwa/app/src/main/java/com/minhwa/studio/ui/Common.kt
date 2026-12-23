package com.minhwa.studio.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.clickable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil.compose.AsyncImage
import com.minhwa.studio.App
import com.minhwa.studio.data.PhotoEdit
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val DAY_MS = 86_400_000L
private val DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd")
fun LocalDate.pretty(): String = format(DATE)

private const val WEEKDAYS = "월화수목금토일"
fun LocalDate.weekday() = WEEKDAYS[dayOfWeek.value - 1].toString()

/** 12월 24일 목요일 */
fun LocalDate.spoken() = "${monthValue}월 ${dayOfMonth}일 ${weekday()}요일"

/** 오후 3:00 */
fun Int.clock() = (if (this < 12 * 60) "오전 " else "오후 ") + shortClock()

/** 3:00 */
fun Int.shortClock() = "%d:%02d".format((this / 60 + 11) % 12 + 1, this % 60)

/** 오늘 날짜. 앱을 켜 둔 채 자정이 지나도 다시 열면 맞게 바뀐다. */
@Composable
fun rememberToday(): LocalDate {
    var today by remember { mutableStateOf(LocalDate.now()) }
    LifecycleResumeEffect(Unit) {
        today = LocalDate.now()
        onPauseOrDispose {}
    }
    return today
}

/** 저장이 끝난 뒤 화면을 옮기는 일이 항상 메인 스레드에서 이뤄지도록 한다. */
@Composable
fun rememberMainScope() = rememberCoroutineScope { Dispatchers.Main.immediate }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Screen(
    title: String,
    onBack: (() -> Unit)? = null,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
    actions: @Composable () -> Unit = {},
    fab: @Composable () -> Unit = {},
    bottomBar: @Composable () -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) = Scaffold(
    topBar = {
        TopAppBar(
            title = { Text(title, maxLines = 1) },
            navigationIcon = {
                if (onBack != null) IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "뒤로") }
            },
            actions = { actions() },
        )
    },
    snackbarHost = { SnackbarHost(snackbar) },
    floatingActionButton = fab,
    bottomBar = bottomBar,
    content = content,
)

@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirm: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismiss: String = "취소",
    onDismissButton: () -> Unit = onDismiss,
) = AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text(title) },
    text = { Text(text) },
    confirmButton = { TextButton(onConfirm) { Text(confirm) } },
    dismissButton = { TextButton(onDismissButton) { Text(dismiss) } },
)

/** 목록 화면의 '추가' 버튼. */
@Composable
fun AddButton(label: String, onClick: () -> Unit) = ExtendedFloatingActionButton(
    onClick = onClick,
    icon = { Icon(Icons.Default.Add, label) },
    text = { Text(label) },
    containerColor = MaterialTheme.colorScheme.primary,
)

/** 직접 입력하지 않고 누르면 선택 창을 여는 칸. */
@Composable
fun PickerField(
    label: String,
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    error: String?,
    showIcon: Boolean = false,
    overlay: @Composable BoxScope.() -> Unit = {},
) = Box(modifier) {
    OutlinedTextField(
        value = text,
        onValueChange = {},
        readOnly = true,
        singleLine = true,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        label = { Text(label) },
        trailingIcon = if (showIcon) ({ Icon(Icons.Default.DateRange, null) }) else null,
        modifier = Modifier.fillMaxWidth().focusProperties { canFocus = false },
    )
    Box(
        Modifier.matchParentSize().clickable(onClick = onClick).semantics {
            role = Role.Button
            contentDescription = "$label 선택"
        },
    )
    overlay()
}

/** 누르면 시계가 뜨는 시각 칸. 값은 자정부터 센 분. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TimeField(label: String, minutes: Int, onChange: (Int) -> Unit, modifier: Modifier = Modifier, error: String? = null) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, minutes.clock(), { open = true }, modifier, error)
    if (open) {
        val state = rememberTimePickerState(minutes / 60, minutes % 60, is24Hour = false)
        AlertDialog(
            onDismissRequest = { open = false },
            title = { Text(label) },
            text = { TimePicker(state) },
            confirmButton = {
                TextButton({
                    onChange(state.hour * 60 + state.minute)
                    open = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton({ open = false }) { Text("취소") } },
        )
    }
}

/** 누르면 달력이 뜨는 날짜 칸. [clearable]이면 지울 수 있다. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(
    label: String,
    value: LocalDate?,
    onChange: (LocalDate?) -> Unit,
    modifier: Modifier = Modifier,
    clearable: Boolean = true,
    error: String? = null,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    PickerField(label, value?.pretty().orEmpty(), { open = true }, modifier, error, showIcon = value == null || !clearable) {
        if (value != null && clearable) {
            IconButton({ onChange(null) }, Modifier.align(Alignment.TopEnd).padding(top = 12.dp, end = 4.dp)) {
                Icon(Icons.Default.Clear, "$label 지우기")
            }
        }
    }
    if (open) {
        val state = rememberDatePickerState((value ?: LocalDate.now()).toEpochDay() * DAY_MS)
        DatePickerDialog(
            onDismissRequest = { open = false },
            confirmButton = {
                TextButton({
                    state.selectedDateMillis?.let { onChange(LocalDate.ofEpochDay(it / DAY_MS)) }
                    open = false
                }) { Text("확인") }
            },
            dismissButton = { TextButton({ open = false }) { Text("취소") } },
        ) { DatePicker(state) }
    }
}

class PhotoPicker(val camera: () -> Unit, val gallery: () -> Unit)

/** 카메라나 앨범에서 고른 사진을 한 장씩 편집하게 한 뒤, 앱 안에 저장된 파일 이름들을 [onPicked]로 넘긴다. */
@Composable
fun rememberPhotoPicker(app: App, onError: (String) -> Unit, onPicked: (List<String>) -> Unit): PhotoPicker {
    val scope = rememberMainScope()
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onError)
    // 편집을 기다리는 사진과 편집을 마친 사진.
    var waiting by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var finished by rememberSaveable { mutableStateOf(ArrayList<String>()) }
    var busy by remember { mutableStateOf(false) }
    fun attempt(message: String, block: suspend () -> Unit) {
        busy = true
        scope.launch {
            try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed(message)
            } finally {
                busy = false
            }
        }
    }
    fun import(block: suspend () -> List<String>) = attempt("사진을 불러오지 못했어요.") { waiting = ArrayList(block()) }

    /** 맨 앞 사진에 [edit]을 적용한다. [all]이면 나머지도 편집 없이 마친다. */
    fun finish(edit: PhotoEdit, all: Boolean) = attempt("사진을 저장하지 못했어요.") {
        var next = edit
        do {
            val name = app.photos.finish(waiting.first(), next)
            finished = ArrayList(finished + name)
            waiting = ArrayList(waiting.drop(1))
            next = PhotoEdit()
        } while (all && waiting.isNotEmpty())
        if (waiting.isEmpty()) {
            val result = finished
            finished = ArrayList()
            picked(result)
        }
    }

    waiting.firstOrNull()?.let { name ->
        val total = waiting.size + finished.size
        PhotoEditor(
            title = if (total > 1) "사진 편집 ${finished.size + 1}/$total" else "사진 편집",
            photo = name,
            load = app.photos::load,
            busy = busy,
            doneLabel = if (waiting.size > 1) "다음" else "등록",
            onDone = { finish(it, all = false) },
            onAddRest = if (waiting.size > 1) ({ finish(it, all = true) }) else null,
            onCancel = {
                val unused = waiting + finished
                waiting = ArrayList()
                finished = ArrayList()
                scope.launch { app.photos.discard(unused) }
            },
        )
    }
    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        if (ok) import { listOf(app.photos.importCapture()) }
    }
    val gallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(10)) { uris ->
        if (uris.isNotEmpty()) import { uris.map { app.photos.import(it) } }
    }
    return PhotoPicker(
        camera = {
            try {
                camera.launch(app.photos.captureUri())
            } catch (e: ActivityNotFoundException) {
                failed("카메라 앱을 찾을 수 없어요.")
            }
        },
        gallery = { gallery.launch(PickVisualMediaRequest(ImageOnly)) },
    )
}

@Composable
fun PhotoViewer(app: App, name: String, onClose: () -> Unit) = ImageViewer(app.photos.file(name), onClose)

/** 크게 보기. 두 손가락으로 확대하거나 두 번 눌러 확대한다. [image]는 파일이나 비트맵. */
@Composable
fun ImageViewer(image: Any, onClose: () -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
                detectTapGestures(onDoubleTap = {
                    scale = if (scale > 1f) 1f else 2.5f
                    offset = Offset.Zero
                })
            }.pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 6f)
                    val limitX = size.width * (scale - 1) / 2
                    val limitY = size.height * (scale - 1) / 2
                    offset = Offset(
                        (offset.x + pan.x).coerceIn(-limitX, limitX),
                        (offset.y + pan.y).coerceIn(-limitY, limitY),
                    )
                }
            },
        ) {
            AsyncImage(
                image, "크게 본 사진",
                Modifier.fillMaxSize().graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            )
            IconButton(onClose, Modifier.align(Alignment.TopEnd).systemBarsPadding().padding(8.dp)) {
                Icon(Icons.Default.Close, "닫기", tint = Color.White)
            }
        }
    }
