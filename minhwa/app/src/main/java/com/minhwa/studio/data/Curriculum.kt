package com.minhwa.studio.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

private const val PAGE_WIDTH = 2000

/** 지금 보여 줄 커리큘럼. [version]은 파일이 바뀔 때마다 달라진다. */
data class CurriculumDoc(val pages: Int, val custom: Boolean, val version: Long)

/** 커리큘럼 파일(PDF 또는 이미지) 보관과 그리기. 올린 파일이 없으면 앱에 들어 있는 기본 PDF를 쓴다. */
class Curriculum(private val context: Context) {
    private val dir = File(context.filesDir, "curriculum").apply { mkdirs() }
    private val uploaded = File(dir, "uploaded")
    private val bundled = File(context.cacheDir, "curriculum-default.pdf")
    private val lock = Mutex()

    val doc = MutableStateFlow<CurriculumDoc?>(null)

    suspend fun load() = withContext(Dispatchers.IO) { lock.withLock { refresh() } }

    /** 열 수 있는 파일인지 확인한 뒤에만 기존 파일을 바꾼다. 못 여는 파일이면 false. */
    suspend fun replace(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        lock.withLock {
            val incoming = File(dir, "incoming")
            try {
                (context.contentResolver.openInputStream(uri) ?: throw IOException()).use { input ->
                    incoming.outputStream().use(input::copyTo)
                }
                if (pageCount(incoming) == 0) return@withLock false
                if (!incoming.renameTo(uploaded)) return@withLock false
                refresh()
                true
            } catch (e: IOException) {
                false
            } catch (e: SecurityException) {
                false
            } finally {
                incoming.delete()
            }
        }
    }

    suspend fun reset() = withContext(Dispatchers.IO) {
        lock.withLock {
            uploaded.delete()
            refresh()
        }
    }

    suspend fun page(index: Int): Bitmap? = withContext(Dispatchers.IO) {
        lock.withLock {
            val file = current() ?: return@withLock null
            runCatching {
                if (!isPdf(file)) return@runCatching decodeImage(file)
                pdf(file) { renderer ->
                    renderer.openPage(index).use { page ->
                        val height = PAGE_WIDTH * page.height / page.width
                        val bitmap = Bitmap.createBitmap(PAGE_WIDTH, height, Bitmap.Config.ARGB_8888)
                        bitmap.eraseColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        trimBottom(bitmap)
                    }
                }
            }.getOrNull()
        }
    }

    private fun refresh() {
        val file = current()
        doc.value = CurriculumDoc(file?.let(::pageCount) ?: 0, uploaded.exists(), System.nanoTime())
    }

    private fun current(): File? {
        if (uploaded.exists()) return uploaded
        return try {
            context.assets.open("curriculum.pdf").use { input -> bundled.outputStream().use(input::copyTo) }
            bundled
        } catch (e: IOException) {
            null
        }
    }

    private fun isPdf(file: File) = file.inputStream().use { input ->
        val head = ByteArray(1024)
        val n = input.read(head)
        n > 0 && String(head, 0, n, Charsets.ISO_8859_1).contains("%PDF-")
    }

    private fun pageCount(file: File): Int = runCatching {
        if (isPdf(file)) pdf(file) { it.pageCount } else decodeImage(file).let { 1 }
    }.getOrDefault(0)

    private fun <T> pdf(file: File, block: (PdfRenderer) -> T): T =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { fd -> PdfRenderer(fd).use(block) }

    private fun decodeImage(file: File): Bitmap =
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = PAGE_WIDTH.toFloat() / maxOf(info.size.width, info.size.height)
            if (scale < 1f) {
                decoder.setTargetSize(
                    (info.size.width * scale).toInt().coerceAtLeast(1),
                    (info.size.height * scale).toInt().coerceAtLeast(1),
                )
            }
        }
}

/** 내용이 끝난 뒤의 흰 여백을 잘라 낸다. 빈 페이지는 그대로 둔다. */
internal fun trimBottom(bitmap: Bitmap): Bitmap {
    val row = IntArray(bitmap.width)
    val last = (bitmap.height - 1 downTo 0).firstOrNull { y ->
        bitmap.getPixels(row, 0, bitmap.width, 0, y, bitmap.width, 1)
        row.any { it != Color.WHITE }
    } ?: return bitmap
    val height = minOf(bitmap.height, last + 1 + bitmap.width / 25)
    return if (height == bitmap.height) bitmap else Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, height)
}
