package com.autocutter.app.engine

import android.content.Context
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class VideoDownloader(private val context: Context) {

    suspend fun downloadFromUrl(
        url: String,
        onProgress: (Float, String) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        try {
            val workDir = File(context.cacheDir, "downloads").apply {
                if (exists()) deleteRecursively()
                mkdirs()
            }

            val outputTemplate = File(workDir, "source_%(id)s.%(ext)s").absolutePath
            val request = YoutubeDLRequest(url.trim()).apply {
                addOption("-f", "bestvideo[ext=mp4]+bestaudio[ext=m4a]/best[ext=mp4]/best")
                addOption("--merge-output-format", "mp4")
                addOption("--no-playlist")
                addOption("-o", outputTemplate)
            }

            YoutubeDL.getInstance().execute(request, "autocutter_dl") { progress, _, line ->
                val normalized = (progress / 100f).coerceIn(0f, 1f)
                onProgress(normalized, line ?: "Загрузка...")
            }

            val downloaded = workDir.listFiles()
                ?.firstOrNull { it.isFile && it.length() > 0 }
                ?: return@withContext Result.failure(IllegalStateException("Файл не найден после скачивания"))

            Result.success(downloaded)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
