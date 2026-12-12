package com.autocutter.app.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.autocutter.app.engine.VideoDownloader
import com.autocutter.app.engine.VideoProcessor
import com.autocutter.app.model.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class UiState(
    val step: AppStep = AppStep.SOURCE_INPUT,
    val urlInput: String = "",
    val sourceVideoFile: File? = null,
    val sourceDurationSec: Float = 0f,
    val downloadProgress: Float = 0f,
    val statusText: String = "",
    val renderCurrentClip: Int = 0,
    val renderTotalClips: Int = 0,
    val config: CutConfig = CutConfig(),
    val outputClips: List<OutputClip> = emptyList(),
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

class AutoCutterViewModel(application: Application) : AndroidViewModel(application) {
    private val downloader = VideoDownloader(application)
    private val processor = VideoProcessor(application)

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    fun updateUrl(url: String) {
        _uiState.update { it.copy(urlInput = url, errorMessage = null) }
    }

    fun startDownloadFromUrl() {
        val url = _uiState.value.urlInput.trim()
        if (url.isBlank()) {
            _uiState.update { it.copy(errorMessage = "Вставь ссылку на видео (YouTube, TikTok, Reels, VK)") }
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    step = AppStep.DOWNLOADING,
                    downloadProgress = 0f,
                    statusText = "Подключение к сервису...",
                    errorMessage = null
                )
            }

            val result = downloader.downloadFromUrl(url) { progress, line ->
                _uiState.update {
                    it.copy(downloadProgress = progress, statusText = line)
                }
            }

            result.fold(
                onSuccess = { file ->
                    val dur = processor.getVideoDurationSec(file)
                    _uiState.update {
                        it.copy(
                            step = AppStep.CONFIRM_ACTION,
                            sourceVideoFile = file,
                            sourceDurationSec = dur,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            step = AppStep.SOURCE_INPUT,
                            errorMessage = "Ошибка загрузки: ${err.localizedMessage ?: "неизвестная ошибка"}"
                        )
                    }
                }
            )
        }
    }

    fun selectLocalVideo(uri: Uri) {
        viewModelScope.launch {
            val file = processor.copyUriToCache(uri, "local_video")
            val dur = processor.getVideoDurationSec(file)
            _uiState.update {
                it.copy(
                    step = AppStep.CONFIRM_ACTION,
                    sourceVideoFile = file,
                    sourceDurationSec = dur,
                    errorMessage = null
                )
            }
        }
    }

    fun proceedToEditor() {
        _uiState.update { it.copy(step = AppStep.EDITOR_CONFIG, errorMessage = null) }
    }

    fun saveOriginalWithoutCutting() {
        val file = _uiState.value.sourceVideoFile ?: return
        viewModelScope.launch {
            val savedUri = processor.saveSingleVideoToGallery(file)
            _uiState.update {
                it.copy(
                    infoMessage = if (savedUri != null) {
                        "Видео сохранено в Movies/AutoCutter без нарезки"
                    } else {
                        "Не удалось сохранить файл"
                    }
                )
            }
        }
    }

    fun updateConfig(transform: (CutConfig) -> CutConfig) {
        _uiState.update { it.copy(config = transform(it.config)) }
    }

    fun selectBannerImage(uri: Uri) {
        viewModelScope.launch {
            val file = processor.copyUriToCache(uri, "ad_banner")
            _uiState.update { state ->
                state.copy(
                    config = state.config.copy(
                        banner = state.config.banner.copy(
                            enabled = true,
                            bannerUri = uri,
                            bannerLocalPath = file.absolutePath
                        )
                    )
                )
            }
        }
    }

    fun startCutting() {
        val source = _uiState.value.sourceVideoFile ?: return
        val config = _uiState.value.config

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    step = AppStep.PROCESSING,
                    renderCurrentClip = 1,
                    renderTotalClips = 1,
                    statusText = "Подготовка пайплайна FFmpeg...",
                    errorMessage = null
                )
            }

            val result = processor.processAndCut(source, config) { cur, total, status ->
                _uiState.update {
                    it.copy(
                        renderCurrentClip = cur,
                        renderTotalClips = total,
                        statusText = status
                    )
                }
            }

            result.fold(
                onSuccess = { clips ->
                    _uiState.update {
                        it.copy(
                            step = AppStep.RESULT,
                            outputClips = clips,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            step = AppStep.EDITOR_CONFIG,
                            errorMessage = "Ошибка обработки: ${err.localizedMessage}"
                        )
                    }
                }
            )
        }
    }

    fun resetToStart() {
        _uiState.update {
            UiState(config = it.config)
        }
    }

    fun clearMessages() {
        _uiState.update { it.copy(errorMessage = null, infoMessage = null) }
    }
}
