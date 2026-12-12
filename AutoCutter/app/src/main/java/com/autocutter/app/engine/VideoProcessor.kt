package com.autocutter.app.engine

import android.content.ContentValues
import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.arthenica.ffmpegkit.FFmpegKit
import com.arthenica.ffmpegkit.ReturnCode
import com.autocutter.app.model.AspectMode
import com.autocutter.app.model.CutConfig
import com.autocutter.app.model.HeaderPosition
import com.autocutter.app.model.OutputClip
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

class VideoProcessor(private val context: Context) {

    fun copyUriToCache(uri: Uri, prefix: String): File {
        val dir = File(context.cacheDir, "inputs").apply { mkdirs() }
        val ext = context.contentResolver.getType(uri)?.substringAfterLast("/") ?: "mp4"
        val outFile = File(dir, "${prefix}_${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(outFile).use { output ->
                input.copyTo(output)
            }
        }
        return outFile
    }

    fun getVideoDurationSec(file: File): Float {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val ms = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            ms / 1000f
        } finally {
            retriever.release()
        }
    }

    suspend fun saveSingleVideoToGallery(sourceFile: File): Uri? = withContext(Dispatchers.IO) {
        exportFileToMovies(sourceFile, "AutoCutter_${System.currentTimeMillis()}.mp4")
    }

    suspend fun processAndCut(
        sourceFile: File,
        config: CutConfig,
        onProgress: (currentClip: Int, totalClips: Int, status: String) -> Unit
    ): Result<List<OutputClip>> = withContext(Dispatchers.IO) {
        try {
            val rawDuration = getVideoDurationSec(sourceFile)
            if (rawDuration <= 0.5f) {
                return@withContext Result.failure(IllegalArgumentException("Не удалось определить длительность видео"))
            }

            val effectiveTotalDuration = rawDuration / config.speedMultiplier
            val clipLen = config.clipDurationSec.coerceAtLeast(3).toFloat()
            val totalClips = max(1, ceil(effectiveTotalDuration / clipLen).toInt())

            val outputDir = File(context.cacheDir, "rendered_${System.currentTimeMillis()}").apply { mkdirs() }
            val resultClips = mutableListOf<OutputClip>()

            val fontPath = listOf(
                "/system/fonts/Roboto-Bold.ttf",
                "/system/fonts/NotoSans-Bold.ttf",
                "/system/fonts/DroidSans-Bold.ttf"
            ).firstOrNull { File(it).exists() } ?: "/system/fonts/Roboto-Regular.ttf"

            for (i in 0 until totalClips) {
                val clipNum = i + 1
                onProgress(clipNum, totalClips, "Рендеринг части $clipNum из $totalClips...")

                val startSourceSec = (i * clipLen) * config.speedMultiplier
                val actualClipDuration = min(clipLen, effectiveTotalDuration - (i * clipLen))
                val outFile = File(outputDir, "part_${clipNum}_of_${totalClips}.mp4")

                val args = buildFfmpegArgs(
                    sourcePath = sourceFile.absolutePath,
                    outputPath = outFile.absolutePath,
                    startSec = startSourceSec,
                    clipDurationSec = actualClipDuration,
                    clipIndex = clipNum,
                    totalClips = totalClips,
                    fontPath = fontPath,
                    config = config
                )

                val session = FFmpegKit.executeWithArguments(args.toTypedArray())
                if (!ReturnCode.isSuccess(session.returnCode) || !outFile.exists()) {
                    return@withContext Result.failure(
                        RuntimeException("Ошибка FFmpeg на части $clipNum: ${session.failStackTrace ?: session.logsAsString}")
                    )
                }

                exportFileToMovies(outFile, "AutoCutter_Part_${clipNum}_of_${totalClips}_${System.currentTimeMillis()}.mp4")
                resultClips.add(OutputClip(clipNum, outFile, actualClipDuration.toInt()))
            }

            Result.success(resultClips)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun fmt(value: Float): String = String.format(Locale.US, "%.2f", value)

    private fun buildFfmpegArgs(
        sourcePath: String,
        outputPath: String,
        startSec: Float,
        clipDurationSec: Float,
        clipIndex: Int,
        totalClips: Int,
        fontPath: String,
        config: CutConfig
    ): List<String> {
        val args = mutableListOf<String>()
        val sourceSliceDuration = clipDurationSec * config.speedMultiplier

        args.addAll(
            listOf(
                "-y",
                "-ss", fmt(startSec),
                "-t", fmt(sourceSliceDuration),
                "-i", sourcePath
            )
        )

        val bannerPath = config.banner.bannerLocalPath
        val hasBanner = config.banner.enabled && !bannerPath.isNullOrBlank() && File(bannerPath).exists()
        if (hasBanner) {
            args.addAll(listOf("-ignore_loop", "0", "-i", bannerPath))
        }

        val filters = mutableListOf<String>()
        var currentVideoLabel = "[0:v]"

        val baseOps = mutableListOf<String>()
        if (config.speedMultiplier != 1.0f) {
            baseOps.add("setpts=PTS/${fmt(config.speedMultiplier)}")
        }
        if (config.mirrorHorizontal) {
            baseOps.add("hflip")
        }
        if (baseOps.isNotEmpty()) {
            filters.add("${currentVideoLabel}${baseOps.joinToString(",")}[v_base]")
            currentVideoLabel = "[v_base]"
        }

        when (config.aspectMode) {
            AspectMode.VERTICAL_BLUR -> {
                filters.add("${currentVideoLabel}split=2[bg][fg]")
                filters.add("[bg]scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920,boxblur=25:5[bg_blur]")
                filters.add("[fg]scale=1080:-2:force_original_aspect_ratio=decrease[fg_scaled]")
                filters.add("[bg_blur][fg_scaled]overlay=(W-w)/2:(H-h)/2[v_aspect]")
                currentVideoLabel = "[v_aspect]"
            }
            AspectMode.VERTICAL_CROP -> {
                filters.add("${currentVideoLabel}scale=1080:1920:force_original_aspect_ratio=increase,crop=1080:1920[v_aspect]")
                currentVideoLabel = "[v_aspect]"
            }
            AspectMode.SQUARE -> {
                filters.add("${currentVideoLabel}scale=1080:1080:force_original_aspect_ratio=increase,crop=1080:1080[v_aspect]")
                currentVideoLabel = "[v_aspect]"
            }
            AspectMode.ORIGINAL -> {
                filters.add("${currentVideoLabel}scale=trunc(iw/2)*2:trunc(ih/2)*2[v_aspect]")
                currentVideoLabel = "[v_aspect]"
            }
        }

        if (config.enableNumbering && config.headerTemplate.isNotBlank()) {
            val rawText = config.headerTemplate
                .replace("{n}", clipIndex.toString())
                .replace("{total}", totalClips.toString())
            val escapedText = escapeDrawtext(rawText)
            val yPos = if (config.headerPosition == HeaderPosition.TOP) "64" else "H-th-72"
            filters.add(
                "${currentVideoLabel}drawtext=fontfile='$fontPath':text='$escapedText':fontcolor=${config.headerTextColor}:fontsize=54:box=1:boxcolor=${config.headerBgColor}:boxborderw=22:x=(w-text_w)/2:y=$yPos[v_text]"
            )
            currentVideoLabel = "[v_text]"
        }

        if (config.showProgressBar) {
            val durStr = fmt(max(0.5f, clipDurationSec))
            filters.add(
                "${currentVideoLabel}drawbox=x=0:y=ih-12:w='iw*(t/$durStr)':h=12:color=0x0A84FF@0.95:t=fill[v_bar]"
            )
            currentVideoLabel = "[v_bar]"
        }

        if (hasBanner) {
            val count = config.banner.showCountPerClip.coerceIn(1, 5)
            val showDur = config.banner.durationPerShowSec.coerceIn(0.5f, clipDurationSec)
            val intervals = computeBannerIntervals(clipDurationSec, count, showDur)

            val enableExpr = intervals.joinToString("+") { (start, end) ->
                "between(t,${fmt(start)},${fmt(end)})"
            }

            val scaleRatio = fmt(config.banner.scalePercent.coerceIn(0.15f, 0.85f))
            filters.add("[1:v]${currentVideoLabel}scale2ref=w='main_w*$scaleRatio':h='ow/mdar'[banner_scaled][base_ref]")
            filters.add(
                "[base_ref][banner_scaled]overlay=x=${config.banner.position.xExpr}:y=${config.banner.position.yExpr}:enable='$enableExpr':shortest=1[v_out]"
            )
            currentVideoLabel = "[v_out]"
        } else {
            filters.add("${currentVideoLabel}copy[v_out]")
        }

        args.addAll(listOf("-filter_complex", filters.joinToString(";")))
        args.addAll(listOf("-map", "[v_out]", "-map", "0:a?"))

        if (config.speedMultiplier != 1.0f) {
            args.addAll(listOf("-af", "atempo=${fmt(config.speedMultiplier)}"))
        }

        args.addAll(
            listOf(
                "-c:v", "mpeg4",
                "-q:v", "3",
                "-pix_fmt", "yuv420p",
                "-c:a", "aac",
                "-b:a", "128k",
                "-t", fmt(clipDurationSec),
                outputPath
            )
        )

        return args
    }

    private fun computeBannerIntervals(
        clipDurationSec: Float,
        count: Int,
        showDurationSec: Float
    ): List<Pair<Float, Float>> {
        if (count <= 0) return emptyList()
        if (count == 1) {
            val start = min(0.5f, clipDurationSec * 0.1f)
            return listOf(start to min(clipDurationSec, start + showDurationSec))
        }
        val intervals = mutableListOf<Pair<Float, Float>>()
        val step = clipDurationSec / count.toFloat()
        for (i in 0 until count) {
            val start = (i * step) + 0.3f
            val end = min(clipDurationSec, start + showDurationSec)
            if (start < clipDurationSec) {
                intervals.add(start to end)
            }
        }
        return intervals
    }

    private fun escapeDrawtext(text: String): String {
        return text
            .replace("\\", "\\\\")
            .replace(":", "\\:")
            .replace("'", "\\'")
            .replace("%", "\\%")
    }

    private fun exportFileToMovies(sourceFile: File, displayName: String): Uri? {
        val resolver = context.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, "${Environment.DIRECTORY_MOVIES}/AutoCutter")
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }

        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            sourceFile.inputStream().use { input ->
                input.copyTo(out)
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            values.clear()
            values.put(MediaStore.Video.Media.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        }
        return uri
    }
}
