package com.minhwa.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.max

private const val MAX_SIDE = 2048

/** 편집 중에는 잘라도 선명하도록 더 크게 둔다. */
private const val EDIT_SIDE = 3200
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

    /** 고른 사진을 편집용으로 앱 안에 복사한다. 촬영 방향 정보도 반영한다. [finish]를 거쳐야 등록용 사진이 된다. */
    suspend fun import(uri: Uri): String = withContext(Dispatchers.IO) {
        val source = if (uri.scheme == "file") ImageDecoder.createSource(File(uri.path!!))
        else ImageDecoder.createSource(context.contentResolver, uri)
        val bitmap = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = EDIT_SIDE.toFloat() / max(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
        save(bitmap, 95)
    }

    suspend fun load(name: String): Bitmap? = withContext(Dispatchers.IO) { BitmapFactory.decodeFile(file(name).path) }

    /** 편집을 적용해 등록용 사진으로 만들고 편집용 파일은 지운다. */
    suspend fun finish(name: String, edit: PhotoEdit): String = withContext(Dispatchers.IO) {
        val source = checkNotNull(BitmapFactory.decodeFile(file(name).path))
        val result = edit.apply(source, MAX_SIDE)
        source.recycle()
        save(result, 88).also { file(name).delete() }
    }

    suspend fun discard(names: List<String>) = withContext(Dispatchers.IO) { names.forEach { file(it).delete() } }

    private fun save(bitmap: Bitmap, quality: Int): String {
        val name = "${UUID.randomUUID()}.jpg"
        file(name).outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.JPEG, quality, it)) }
        bitmap.recycle()
        return name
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
