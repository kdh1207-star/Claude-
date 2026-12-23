package com.minhwa.studio.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.minhwa.studio.data.Crop
import com.minhwa.studio.data.CropHandle
import com.minhwa.studio.data.PhotoEdit
import com.minhwa.studio.data.drag
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

private const val MAX_ANGLE = 45f
private val Dark = Color(0xFF17150F)
private val Accent = Color(0xFFEDB441)

/**
 * 사진 등록 전 편집 화면. [title]이 바뀌면 다음 사진이다.
 * [onAddRest]가 있으면 남은 사진을 편집 없이 한꺼번에 등록하는 버튼을 보여 준다.
 */
@Composable
fun PhotoEditor(
    title: String,
    photo: String,
    load: suspend (String) -> Bitmap?,
    busy: Boolean,
    doneLabel: String,
    onDone: (PhotoEdit) -> Unit,
    onAddRest: ((PhotoEdit) -> Unit)?,
    onCancel: () -> Unit,
) {
    var edit by rememberSaveable(photo) { mutableStateOf(PhotoEdit()) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    val bitmap by produceState<Bitmap?>(null, photo) {
        value = null
        value = load(photo)
        if (value == null) onCancel()
    }

    Dialog({ leaving = true }, DialogProperties(usePlatformDefaultWidth = false, dismissOnClickOutside = false)) {
        Column(Modifier.fillMaxSize().background(Dark).systemBarsPadding()) {
            Row(Modifier.fillMaxWidth().padding(4.dp), verticalAlignment = Alignment.CenterVertically) {
                EditorButton("취소", !busy) { leaving = true }
                Text(title, Modifier.weight(1f), Color.White, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
                EditorButton(doneLabel, bitmap != null && !busy, Accent) { onDone(edit) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                bitmap?.let { CropArea(it, edit) { c -> edit = edit.copy(crop = c) } }
                if (bitmap == null || busy) CircularProgressIndicator(color = Accent)
            }
            Text(
                "%.1f°".format(edit.angle).replace("-0.0", "0.0"), Modifier.fillMaxWidth().padding(top = 8.dp),
                if (edit.angle == 0f) Color.White else Accent, textAlign = TextAlign.Center,
            )
            AngleRuler(edit.angle) { edit = edit.copy(angle = it) }
            val ready = bitmap != null && !busy
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                EditorButton("90° 회전", ready) { edit = edit.rotate() }
                EditorButton("좌우 반전", ready) { edit = edit.flipHorizontal() }
                EditorButton("상하 반전", ready) { edit = edit.flipVertical() }
                EditorButton("처음으로", ready && edit != PhotoEdit()) { edit = PhotoEdit() }
            }
            if (onAddRest != null) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    EditorButton("나머지는 편집 없이 모두 등록", ready, Accent) { onAddRest(edit) }
                }
            }
        }
        if (leaving) {
            ConfirmDialog(
                "사진을 등록하지 않고 나갈까요?", "고른 사진이 등록되지 않아요.", "나가기",
                onConfirm = { leaving = false; onCancel() },
                onDismiss = { leaving = false },
                dismiss = "계속 편집",
            )
        }
    }
}

@Composable
private fun EditorButton(label: String, enabled: Boolean, color: Color = Color.White, onClick: () -> Unit) = TextButton(
    onClick,
    Modifier.heightIn(min = 52.dp),
    enabled,
    contentPadding = PaddingValues(horizontal = 10.dp),
    colors = ButtonDefaults.textButtonColors(contentColor = color, disabledContentColor = Color.White.copy(alpha = .35f)),
) { Text(label, style = MaterialTheme.typography.bodyMedium, maxLines = 1) }

/** 사진과 자르기 틀. 모서리나 변을 끌어 자르고, 안쪽을 끌면 틀이 움직인다. */
@Composable
private fun CropArea(bitmap: Bitmap, edit: PhotoEdit, onCrop: (Crop) -> Unit) = BoxWithConstraints(Modifier.fillMaxSize()) {
    val density = LocalDensity.current
    val margin = with(density) { 24.dp.toPx() }
    val reach = with(density) { 32.dp.toPx() }
    val (frameWidth, frameHeight) = edit.frame(bitmap.width, bitmap.height)
    val scale = min((constraints.maxWidth - 2 * margin) / frameWidth, (constraints.maxHeight - 2 * margin) / frameHeight)
    val area = Rect(
        Offset((constraints.maxWidth - frameWidth * scale) / 2, (constraints.maxHeight - frameHeight * scale) / 2),
        Size(frameWidth * scale, frameHeight * scale),
    )
    val currentArea by rememberUpdatedState(area)
    val currentCrop by rememberUpdatedState(edit.crop)
    val change by rememberUpdatedState(onCrop)
    val paint = remember { Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG) }

    Canvas(
        Modifier.fillMaxSize().systemGestureExclusion().semantics { contentDescription = "자르기 틀" }.pointerInput(Unit) {
            // 끌기 시작한 때의 틀과 그 뒤 움직인 거리로 계산해, 빠르게 끌어도 손가락을 놓치지 않는다.
            var handle: CropHandle? = null
            var origin = Crop()
            var moved = Offset.Zero
            detectDragGestures(
                onDragStart = { at ->
                    origin = currentCrop
                    moved = Offset.Zero
                    val r = currentCrop.on(currentArea)
                    // 가까운 쪽 변을 잡는다. 틀이 작아 양쪽이 다 가까워도 하나만 잡힌다.
                    fun side(p: Float, low: Float, high: Float) = when {
                        abs(p - low) < reach && abs(p - low) <= abs(p - high) -> -1
                        abs(p - high) < reach -> 1
                        else -> 0
                    }
                    handle = if (r.inflate(reach).contains(at)) CropHandle(side(at.x, r.left, r.right), side(at.y, r.top, r.bottom)) else null
                },
            ) { event, amount ->
                event.consume()
                moved += amount
                handle?.let { change(origin.drag(it, moved.x / currentArea.width, moved.y / currentArea.height)) }
            }
        },
    ) {
        clipRect(area.left, area.top, area.right, area.bottom) {
            drawIntoCanvas {
                val canvas = it.nativeCanvas
                canvas.save()
                canvas.translate(area.left, area.top)
                canvas.scale(scale, scale)
                canvas.drawBitmap(bitmap, edit.matrix(bitmap.width, bitmap.height), paint)
                canvas.restore()
            }
        }
        drawCropFrame(area, edit.crop.on(area))
    }
}

private fun Crop.on(area: Rect) = Rect(
    area.left + left * area.width, area.top + top * area.height,
    area.left + right * area.width, area.top + bottom * area.height,
)

private fun DrawScope.drawCropFrame(area: Rect, r: Rect) {
    val shade = Dark.copy(alpha = .7f)
    drawRect(shade, area.topLeft, Size(area.width, r.top - area.top))
    drawRect(shade, Offset(area.left, r.bottom), Size(area.width, area.bottom - r.bottom))
    drawRect(shade, Offset(area.left, r.top), Size(r.left - area.left, r.height))
    drawRect(shade, Offset(r.right, r.top), Size(area.right - r.right, r.height))
    val thin = Color.White.copy(alpha = .45f)
    for (i in 1..2) {
        val x = r.left + r.width * i / 3
        val y = r.top + r.height * i / 3
        drawLine(thin, Offset(x, r.top), Offset(x, r.bottom), 1.dp.toPx())
        drawLine(thin, Offset(r.left, y), Offset(r.right, y), 1.dp.toPx())
    }
    drawRect(Color.White, r.topLeft, r.size, style = Stroke(1.5.dp.toPx()))
    val arm = 22.dp.toPx()
    val thick = 4.dp.toPx()
    for ((corner, sx, sy) in listOf(
        Triple(r.topLeft, 1, 1), Triple(r.topRight, -1, 1), Triple(r.bottomLeft, 1, -1), Triple(r.bottomRight, -1, -1),
    )) {
        drawLine(Color.White, corner, corner + Offset(arm * sx, 0f), thick)
        drawLine(Color.White, corner, corner + Offset(0f, arm * sy), thick)
    }
}

/** 좌우로 밀어 각도를 맞추는 눈금자. 0도 근처에서는 딱 0도에 붙는다. */
@Composable
private fun AngleRuler(angle: Float, onChange: (Float) -> Unit) {
    val current by rememberUpdatedState(angle)
    val change by rememberUpdatedState(onChange)
    Canvas(
        Modifier.fillMaxWidth().height(56.dp).semantics {
            contentDescription = "각도 조절"
            progressBarRangeInfo = ProgressBarRangeInfo(angle, -MAX_ANGLE..MAX_ANGLE)
            setProgress { change(it.coerceIn(-MAX_ANGLE, MAX_ANGLE)); true }
        }.pointerInput(Unit) {
            var raw = 0f
            detectHorizontalDragGestures(onDragStart = { raw = current }) { event, dx ->
                event.consume()
                raw = (raw - dx / 9.dp.toPx()).coerceIn(-MAX_ANGLE, MAX_ANGLE)
                change(if (abs(raw) < 0.6f) 0f else (raw * 10).roundToInt() / 10f)
            }
        },
    ) {
        val step = 9.dp.toPx()
        for (degree in -MAX_ANGLE.toInt()..MAX_ANGLE.toInt()) {
            val x = center.x + (degree - angle) * step
            if (x < 0 || x > size.width) continue
            val major = degree % 5 == 0
            val fade = 1f - abs(x - center.x) / center.x * .8f
            val length = (if (major) 22 else 13).dp.toPx()
            drawLine(
                Color.White.copy(alpha = fade * if (major) 1f else .6f),
                Offset(x, center.y - length / 2), Offset(x, center.y + length / 2), (if (degree == 0) 3f else 1.5f).dp.toPx(),
            )
        }
        drawLine(Accent, Offset(center.x, center.y - 20.dp.toPx()), Offset(center.x, center.y + 20.dp.toPx()), 2.5.dp.toPx())
    }
}
