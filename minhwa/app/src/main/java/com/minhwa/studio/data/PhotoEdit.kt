package com.minhwa.studio.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import java.io.Serializable
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

const val MIN_CROP = 0.1f

/** 자를 영역. 사진 전체를 0~1로 본 비율이다. */
data class Crop(val left: Float = 0f, val top: Float = 0f, val right: Float = 1f, val bottom: Float = 1f) : Serializable

/**
 * 사진 편집 상태. 원본에 좌우 반전 → 90도 단위 회전 → 미세 각도 → 자르기 순서로 적용한다.
 * 미세 각도를 주면 빈 모서리가 생기지 않을 만큼 자동으로 확대한다.
 */
data class PhotoEdit(
    val mirrored: Boolean = false,
    val quarters: Int = 0,
    val angle: Float = 0f,
    val crop: Crop = Crop(),
) : Serializable {

    /** 지금 보이는 모습을 시계 방향으로 90도. */
    fun rotate() = copy(
        quarters = (quarters + 1) % 4,
        crop = Crop(1 - crop.bottom, crop.left, 1 - crop.top, crop.right),
    )

    fun flipHorizontal() = copy(
        mirrored = !mirrored, quarters = (4 - quarters) % 4, angle = -angle,
        crop = crop.copy(left = 1 - crop.right, right = 1 - crop.left),
    )

    fun flipVertical() = copy(
        mirrored = !mirrored, quarters = (6 - quarters) % 4, angle = -angle,
        crop = crop.copy(top = 1 - crop.bottom, bottom = 1 - crop.top),
    )

    /** 90도 회전까지 반영한 가로, 세로 크기. */
    fun frame(width: Int, height: Int): Pair<Float, Float> =
        if (quarters % 2 == 0) width.toFloat() to height.toFloat() else height.toFloat() to width.toFloat()

    /** 원본 좌표를 [frame] 좌표로 옮기는 변환 (자르기 전). */
    fun matrix(width: Int, height: Int): Matrix {
        val (w, h) = frame(width, height)
        val radians = Math.toRadians(abs(angle).toDouble())
        val zoom = (cos(radians) + sin(radians) * max(w / h, h / w)).toFloat()
        return Matrix().apply {
            postTranslate(-width / 2f, -height / 2f)
            if (mirrored) postScale(-1f, 1f)
            postRotate(90f * quarters + angle)
            postScale(zoom, zoom)
            postTranslate(w / 2, h / 2)
        }
    }

    /** 편집을 적용하고 긴 변이 [maxSide]를 넘지 않게 줄인 새 비트맵. */
    fun apply(source: Bitmap, maxSide: Int): Bitmap {
        val (w, h) = frame(source.width, source.height)
        val cropWidth = (crop.right - crop.left) * w
        val cropHeight = (crop.bottom - crop.top) * h
        val scale = min(1f, maxSide / max(cropWidth, cropHeight))
        val out = Bitmap.createBitmap(
            (cropWidth * scale).roundToInt().coerceAtLeast(1),
            (cropHeight * scale).roundToInt().coerceAtLeast(1),
            Bitmap.Config.ARGB_8888,
        )
        Canvas(out).apply {
            scale(scale, scale)
            translate(-crop.left * w, -crop.top * h)
            drawBitmap(source, matrix(source.width, source.height), Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        }
        return out
    }
}

/** 잡고 끄는 곳. 가로 [x], 세로 [y]가 각각 -1(왼쪽/위), 1(오른쪽/아래), 0(해당 없음). 둘 다 0이면 전체 이동. */
data class CropHandle(val x: Int, val y: Int)

fun Crop.drag(handle: CropHandle, dx: Float, dy: Float): Crop {
    if (handle.x == 0 && handle.y == 0) {
        val mx = dx.coerceIn(-left, 1 - right)
        val my = dy.coerceIn(-top, 1 - bottom)
        return Crop(left + mx, top + my, right + mx, bottom + my)
    }
    return Crop(
        if (handle.x < 0) (left + dx).coerceIn(0f, max(0f, right - MIN_CROP)) else left,
        if (handle.y < 0) (top + dy).coerceIn(0f, max(0f, bottom - MIN_CROP)) else top,
        if (handle.x > 0) (right + dx).coerceIn(min(1f, left + MIN_CROP), 1f) else right,
        if (handle.y > 0) (bottom + dy).coerceIn(min(1f, top + MIN_CROP), 1f) else bottom,
    )
}
