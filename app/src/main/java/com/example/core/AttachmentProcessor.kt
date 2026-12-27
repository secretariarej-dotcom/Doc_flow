package com.example.core

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

data class PreparedAttachmentChunk(
    val fileName: String,
    val mimeType: String,
    val category: String,
    val originalSizeBytes: Long,
    val chunkIndex: Int,
    val chunkCount: Int,
    val dataBase64: String
)

object AttachmentProcessor {

    const val MAX_IMAGE_DIMENSION = 1280
    const val MAX_PDF_BYTES = 4_200_000L // ~4.2 MB per PDF safety cap
    const val MAX_RAW_CHUNK_BYTES = 340_000 // ~453 KB in Base64, safely below 600k rule & 1 MiB doc limit
    const val MAX_CHUNKS_PER_FILE = 18

    fun resolveDisplayNameAndSize(context: Context, uri: Uri): Pair<String, Long> {
        var name = "documento"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            val raw = cursor.getString(nameIdx)
                            if (!raw.isNullOrBlank()) name = raw
                        }
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                            size = cursor.getLong(sizeIdx)
                        }
                    }
                }
        }
        return sanitizeFileName(name) to size
    }

    fun resolveMimeType(context: Context, uri: Uri, fallbackName: String = ""): String {
        val detected = runCatching { context.contentResolver.getType(uri) }.getOrNull().orEmpty().lowercase()
        return when {
            detected == "application/pdf" || fallbackName.lowercase().endsWith(".pdf") -> "application/pdf"
            detected == "image/png" -> "image/png"
            detected.startsWith("image/") -> "image/jpeg"
            else -> "application/pdf"
        }
    }

    fun sanitizeFileName(raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9._\\- ]"), "_")
        return cleaned.take(120).ifBlank { "documento" }
    }

    suspend fun prepareFromUri(
        context: Context,
        uri: Uri,
        fileName: String,
        mimeType: String,
        category: String
    ): Result<List<PreparedAttachmentChunk>> = withContext(Dispatchers.IO) {
        runCatching {
            val isImage = mimeType.startsWith("image/")
            val (finalBytes, finalMime, finalName) = if (isImage) {
                val compressed = compressImageToJpeg(context, uri)
                val outName = if (fileName.lowercase().endsWith(".jpg") || fileName.lowercase().endsWith(".jpeg")) {
                    fileName
                } else {
                    fileName.substringBeforeLast('.') + ".jpg"
                }
                Triple(compressed, "image/jpeg", sanitizeFileName(outName))
            } else {
                val bytes = readBytesWithCap(context, uri, MAX_PDF_BYTES)
                val outName = if (fileName.lowercase().endsWith(".pdf")) fileName else "$fileName.pdf"
                Triple(bytes, "application/pdf", sanitizeFileName(outName))
            }
            chunkBytes(finalBytes, finalName, finalMime, category)
        }
    }

    fun chunkBytes(
        bytes: ByteArray,
        fileName: String,
        mimeType: String,
        category: String
    ): List<PreparedAttachmentChunk> {
        require(bytes.isNotEmpty()) { "Arquivo vazio: $fileName" }
        require(bytes.size.toLong() <= MAX_PDF_BYTES + 1_200_000L) { "Arquivo muito grande ($fileName). Limite de 4 MB por arquivo." }

        val safeMime = when (mimeType) {
            "application/pdf", "image/jpeg", "image/png" -> mimeType
            else -> "application/pdf"
        }
        val safeName = sanitizeFileName(fileName)
        val totalChunks = ((bytes.size + MAX_RAW_CHUNK_BYTES - 1) / MAX_RAW_CHUNK_BYTES).coerceAtLeast(1)
        require(totalChunks <= MAX_CHUNKS_PER_FILE) { "Arquivo excede o limite de partes ($safeName)." }

        return (0 until totalChunks).map { idx ->
            val start = idx * MAX_RAW_CHUNK_BYTES
            val end = minOf(bytes.size, start + MAX_RAW_CHUNK_BYTES)
            val slice = bytes.copyOfRange(start, end)
            val b64 = Base64.encodeToString(slice, Base64.NO_WRAP)
            PreparedAttachmentChunk(
                fileName = safeName,
                mimeType = safeMime,
                category = category,
                originalSizeBytes = bytes.size.toLong(),
                chunkIndex = idx,
                chunkCount = totalChunks,
                dataBase64 = b64
            )
        }
    }

    private fun readBytesWithCap(context: Context, uri: Uri, maxBytes: Long): ByteArray {
        val stream = context.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Não foi possível abrir o arquivo selecionado.")
        return stream.use { input ->
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read <= 0) break
                total += read
                if (total > maxBytes) {
                    throw IllegalArgumentException("Arquivo PDF maior que ${maxBytes / (1024 * 1024)} MB. Reduza o tamanho antes de enviar.")
                }
                out.write(buffer, 0, read)
            }
            out.toByteArray()
        }
    }

    private fun compressImageToJpeg(context: Context, uri: Uri): ByteArray {
        val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, boundsOpts)
        }
        var sample = 1
        while (boundsOpts.outWidth / sample > MAX_IMAGE_DIMENSION * 2 || boundsOpts.outHeight / sample > MAX_IMAGE_DIMENSION * 2) {
            sample *= 2
        }
        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
        val original = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, decodeOpts)
        } ?: throw IllegalStateException("Não foi possível ler a imagem selecionada.")

        val maxSide = maxOf(original.width, original.height)
        val scaled = if (maxSide > MAX_IMAGE_DIMENSION) {
            val ratio = MAX_IMAGE_DIMENSION.toFloat() / maxSide.toFloat()
            Bitmap.createScaledBitmap(
                original,
                (original.width * ratio).toInt().coerceAtLeast(1),
                (original.height * ratio).toInt().coerceAtLeast(1),
                true
            )
        } else {
            original
        }
        try {
            var quality = 76
            var result: ByteArray
            do {
                val out = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, quality, out)
                result = out.toByteArray()
                quality -= 12
            } while (result.size > 380_000 && quality >= 35)
            return result
        } finally {
            if (scaled !== original) scaled.recycle()
            original.recycle()
        }
    }

    fun formatSize(bytes: Long): String = when {
        bytes <= 0L -> ""
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${bytes / 1024L} KB"
        else -> String.format(java.util.Locale("pt", "BR"), "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
