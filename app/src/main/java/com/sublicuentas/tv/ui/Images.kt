package com.sublicuentas.tv.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import com.sublicuentas.tv.data.Xtream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

/** Cargador de imágenes propio: memoria + disco, con muestreo para no gastar RAM. */
object Images {
    private val mem = object : LruCache<String, Bitmap>((Runtime.getRuntime().maxMemory() / 1024 / 6).toInt()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }
    private val gate = Semaphore(6)
    private var dir: File? = null

    fun init(context: Context) {
        val d = File(context.cacheDir, "img").apply { mkdirs() }
        dir = d
        // limpia imágenes de más de 10 días para no llenar el equipo
        Thread {
            val limite = System.currentTimeMillis() - 10L * 24 * 3600 * 1000
            d.listFiles()?.forEach { if (it.lastModified() < limite) it.delete() }
        }.start()
    }

    fun cached(url: String, w: Int): Bitmap? = mem.get("$w|$url")

    private fun hash(s: String): String =
        MessageDigest.getInstance("MD5").digest(s.toByteArray()).joinToString("") { "%02x".format(it) }

    suspend fun load(url: String, targetW: Int): Bitmap? {
        mem.get("$targetW|$url")?.let { return it }
        return gate.withPermit {
            withContext(Dispatchers.IO) {
                try {
                    val d = dir
                    val file: File? = if (d != null) File(d, hash(url)) else null
                    val bytes: ByteArray = if (file != null && file.exists() && file.length() > 0L) {
                        file.readBytes()
                    } else {
                        val c = Xtream.open(url, 8000, 15000)
                        if (c.responseCode !in 200..299) { c.disconnect(); return@withContext null }
                        val b = Xtream.body(c).use { it.readBytes() }
                        c.disconnect()
                        file?.writeBytes(b)
                        b
                    }
                    decode(bytes, targetW)?.also { mem.put("$targetW|$url", it) }
                } catch (_: Throwable) { null }
            }
        }
    }

    private fun decode(bytes: ByteArray, targetW: Int): Bitmap? {
        val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
        if (o.outWidth <= 0) return null
        var sample = 1
        while (o.outWidth / (sample * 2) >= targetW) sample *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.RGB_565 }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o2)
    }
}

@Composable
fun RemoteImage(
    url: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    targetWidth: Int = 360
) {
    val u = url?.takeIf { it.startsWith("http") } ?: ""
    val bmp by produceState<ImageBitmap?>(initialValue = if (u.isEmpty()) null else Images.cached(u, targetWidth)?.asImageBitmap(), u, targetWidth) {
        if (value == null && u.isNotEmpty()) value = Images.load(u, targetWidth)?.asImageBitmap()
    }
    Box(modifier.background(Subli.Card)) {
        bmp?.let { Image(bitmap = it, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = contentScale) }
    }
}
