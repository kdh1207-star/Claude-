package com.minhwa.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max

private const val MAX_SIDE = 2048
private const val DAY_MS = 24 * 60 * 60 * 1000L

/** 사진을 앱 안으로 복사해 보관한다. 갤러리에서 원본을 지워도 앱의 사진은 남는다. */
class Photos(private val context: Context) {
    private val dir = File(context.filesDir, "photos").apply { mkdirs() }
    private val captureFile = File(context.cacheDir, "camera/capture.jpg")

    fun file(name: String) = File(dir, name)

    fun captureUri(): Uri {
        captureFile.parentFile?.mkdirs()
        return FileProvider.getUriForFile(context, "${context.packageName}.files", captureFile)
    }

    suspend fun importCapture(): String = import(Uri.fromFile(captureFile)).also { captureFile.delete() }

    /** 회전 정보를 반영하고 크기를 줄여 JPEG로 저장한 뒤 파일 이름을 돌려준다. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val source = if (uri.scheme == "file") ImageDecoder.createSource(File(uri.path!!))
        else ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = MAX_SIDE.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
        val name = "${UUID.randomUUID()}.jpg"
        file(name).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it)) }
        bitmap.recycle()
        name
    }

    /** 저장하지 않고 나간 사진, 삭제한 작품의 사진을 정리한다. 작성 중일 수 있는 최근 파일은 남긴다. */
    suspend fun sweep(used: Collection<String>) = withContext(Dispatchers.IO) {
        val keep = used.toSet()
        val cutoff = System.currentTimeMillis() - DAY_MS
        dir.listFiles().orEmpty()
            .filter { it.name !in keep && it.lastModified() < cutoff }
            .forEach { it.delete() }
    }
}
