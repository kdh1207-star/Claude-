package com.minhwa.studio.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia.ImageOnly
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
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
import coil.compose.AsyncImage
import com.minhwa.studio.App
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.format.DateTimeFormatter

private const val DAY_MS = 86_400_000L
private val DATE = DateTimeFormatter.ofPattern("yyyy.MM.dd")
fun LocalDate.pretty(): String = format(DATE)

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
    supporting: String? = null,
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(),
) {
    var open by rememberSaveable { mutableStateOf(false) }
    Box(modifier) {
        OutlinedTextField(
            value = value?.pretty().orEmpty(),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            isError = error != null,
            supportingText = (error ?: supporting)?.let { { Text(it) } },
            label = { Text(label) },
            colors = colors,
            trailingIcon = { if (value == null || !clearable) Icon(Icons.Default.DateRange, null) },
            modifier = Modifier.fillMaxWidth().focusProperties { canFocus = false },
        )
        Box(
            Modifier.matchParentSize().clickable { open = true }.semantics {
                role = Role.Button
                contentDescription = "$label 선택"
            },
        )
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

/** 카메라나 앨범에서 고른 사진을 앱 안에 복사하고 파일 이름을 [onPicked]로 넘긴다. */
@Composable
fun rememberPhotoPicker(app: App, onError: (String) -> Unit, onPicked: (List<String>) -> Unit): PhotoPicker {
    val scope = rememberMainScope()
    val picked by rememberUpdatedState(onPicked)
    val failed by rememberUpdatedState(onError)
    fun import(block: suspend () -> List<String>) {
        scope.launch {
            val files = try {
                block()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                failed("사진을 불러오지 못했어요.")
                return@launch
            }
            picked(files)
        }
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

/** 사진 크게 보기. 두 손가락으로 확대할 수 있다. */
@Composable
fun PhotoViewer(app: App, name: String, onClose: () -> Unit) =
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false)) {
        var scale by remember { mutableFloatStateOf(1f) }
        var offset by remember { mutableStateOf(Offset.Zero) }
        Box(
            Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {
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
                app.photos.file(name), "크게 본 사진",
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
