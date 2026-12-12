package com.autocutter.app.ui

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.autocutter.app.model.*
import com.autocutter.app.ui.components.AppleSegmentedRow
import com.autocutter.app.ui.components.BannerPositionPreviewGrid
import com.autocutter.app.ui.components.LiquidGlassCard
import com.autocutter.app.ui.theme.*
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun AutoCutterScreen(vm: AutoCutterViewModel = viewModel()) {
    val state by vm.uiState.collectAsState()
    val context = LocalContext.current

    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.selectLocalVideo(uri)
    }

    val bannerPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) vm.selectBannerImage(uri)
    }

    // Фоновый градиент с мягкими неоново-стеклянными сферами (Apple Mesh Gradient)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A0D16),
                        ObsidianBg,
                        Color(0xFF080A12)
                    )
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 18.dp)
        ) {
            TopHeaderBar(
                step = state.step,
                onReset = { vm.resetToStart() }
            )

            state.errorMessage?.let { err ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF3A161C),
                    border = BorderStroke(1.dp, Color(0xFFFF453A).copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = Color(0xFFFF453A))
                        Spacer(Modifier.width(10.dp))
                        Text(err, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
                    }
                }
            }

            state.infoMessage?.let { info ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    shape = RoundedCornerShape(18.dp),
                    color = Color(0xFF133322),
                    border = BorderStroke(1.dp, AppleMint.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AppleMint)
                        Spacer(Modifier.width(10.dp))
                        Text(info, style = MaterialTheme.typography.bodyMedium, color = Color.White, modifier = Modifier.weight(1f))
                    }
                }
            }

            AnimatedContent(
                targetState = state.step,
                label = "step_transition",
                modifier = Modifier.weight(1f)
            ) { currentStep ->
                when (currentStep) {
                    AppStep.SOURCE_INPUT -> SourceInputStep(
                        url = state.urlInput,
                        onUrlChange = vm::updateUrl,
                        onDownloadClick = vm::startDownloadFromUrl,
                        onPickGalleryClick = {
                            videoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                        }
                    )

                    AppStep.DOWNLOADING -> ProgressStep(
                        title = "Скачиваем видео...",
                        subtitle = state.statusText,
                        progress = state.downloadProgress
                    )

                    AppStep.CONFIRM_ACTION -> ConfirmActionStep(
                        durationSec = state.sourceDurationSec,
                        onCutYes = vm::proceedToEditor,
                        onKeepOriginal = vm::saveOriginalWithoutCutting
                    )

                    AppStep.EDITOR_CONFIG -> EditorConfigStep(
                        durationSec = state.sourceDurationSec,
                        config = state.config,
                        onUpdateConfig = vm::updateConfig,
                        onPickBanner = {
                            bannerPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onStartRender = vm::startCutting
                    )

                    AppStep.PROCESSING -> ProgressStep(
                        title = "Нарезка и рендер (${state.renderCurrentClip}/${state.renderTotalClips})",
                        subtitle = state.statusText,
                        progress = if (state.renderTotalClips > 0) {
                            state.renderCurrentClip.toFloat() / state.renderTotalClips.toFloat()
                        } else 0f
                    )

                    AppStep.RESULT -> ResultStep(
                        clips = state.outputClips,
                        onShareClip = { clip ->
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.provider",
                                clip.file
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "video/mp4"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Поделиться частью ${clip.index}"))
                        },
                        onNewProject = vm::resetToStart
                    )
                }
            }
        }
    }
}

@Composable
private fun TopHeaderBar(step: AppStep, onReset: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(AppleBlue, AppleIndigo))),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.ContentCut, contentDescription = null, tint = Color.White, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column {
                Text("AutoCutter", style = MaterialTheme.typography.titleLarge)
                Text("Умная нарезка и реклама", style = MaterialTheme.typography.bodyMedium)
            }
        }

        if (step != AppStep.SOURCE_INPUT && step != AppStep.DOWNLOADING && step != AppStep.PROCESSING) {
            FilledTonalIconButton(
                onClick = onReset,
                colors = IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = Color(0xFF1C202E),
                    contentColor = TextPrimary
                )
            ) {
                Icon(Icons.Rounded.Home, contentDescription = "В начало")
            }
        }
    }
}

@Composable
private fun SourceInputStep(
    url: String,
    onUrlChange: (String) -> Unit,
    onDownloadClick: () -> Unit,
    onPickGalleryClick: () -> Unit
) {
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(6.dp))

        LiquidGlassCard(highlight = true) {
            Text("Скачать по ссылке", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                "Поддерживаются YouTube, Shorts, TikTok, Instagram Reels, VK и десятки других сервисов.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(16.dp))

            OutlinedTextField(
                value = url,
                onValueChange = onUrlChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("https://youtube.com/watch?v=...") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                trailingIcon = {
                    IconButton(onClick = {
                        clipboard.getText()?.text?.let { onUrlChange(it) }
                    }) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = "Вставить", tint = AppleBlue)
                    }
                }
            )

            Spacer(Modifier.height(14.dp))

            Button(
                onClick = onDownloadClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppleBlue)
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Скачать видео", style = MaterialTheme.typography.labelLarge)
            }
        }

        LiquidGlassCard {
            Text("Или выбери из галереи", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Если длинная история уже сохранена на телефоне — открой её сразу для нарезки.",
                style = MaterialTheme.typography.bodyMedium
            )
            Spacer(Modifier.height(14.dp))

            FilledTonalButton(
                onClick = onPickGalleryClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF232738),
                    contentColor = TextPrimary
                )
            ) {
                Icon(Icons.Rounded.VideoLibrary, contentDescription = null, tint = AppleBlue)
                Spacer(Modifier.width(8.dp))
                Text("Открыть галерею", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun ConfirmActionStep(
    durationSec: Float,
    onCutYes: () -> Unit,
    onKeepOriginal: () -> Unit
) {
    val minutes = (durationSec / 60).toInt()
    val seconds = (durationSec % 60).toInt()

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassCard(highlight = true) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(CircleShape)
                    .background(AppleMint.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AppleMint, modifier = Modifier.size(30.dp))
            }

            Spacer(Modifier.height(16.dp))
            Text("Видео готово к работе", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(6.dp))
            Text(
                "Длительность ролика: ${minutes} мин ${seconds} сек. Нарезать его на части и добавить рекламу?",
                style = MaterialTheme.typography.bodyMedium
            )

            Spacer(Modifier.height(22.dp))

            Button(
                onClick = onCutYes,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AppleBlue)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("Да, нарезать на части", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(10.dp))

            OutlinedButton(
                onClick = onKeepOriginal,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, GlassStrokeLight)
            ) {
                Text("Нет, просто сохранить оригинал", color = TextPrimary)
            }
        }
    }
}

@Composable
private fun EditorConfigStep(
    durationSec: Float,
    config: CutConfig,
    onUpdateConfig: ((CutConfig) -> CutConfig) -> Unit,
    onPickBanner: () -> Unit,
    onStartRender: () -> Unit
) {
    val presets = listOf(15, 30, 45, 60)
    val selectedPresetIdx = presets.indexOf(config.clipDurationSec).let { if (it == -1) 1 else it }
    val estimatedParts = max(1, ceil((durationSec / config.speedMultiplier) / config.clipDurationSec).toInt())

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Нарезка и длительность
        LiquidGlassCard(highlight = true) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Длительность частей", style = MaterialTheme.typography.titleMedium)
                Text(
                    "≈ $estimatedParts част.",
                    style = MaterialTheme.typography.labelLarge,
                    color = AppleBlue
                )
            }
            Spacer(Modifier.height(12.dp))
            AppleSegmentedRow(
                options = presets.map { "${it} сек" },
                selectedIndex = selectedPresetIdx,
                onSelect = { idx ->
                    onUpdateConfig { it.copy(clipDurationSec = presets[idx]) }
                }
            )
        }

        // 2. Автонумерация частей
        LiquidGlassCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Автонумерация частей", style = MaterialTheme.typography.titleMedium)
                    Text("Писать номер части поверх видео", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = config.enableNumbering,
                    onCheckedChange = { checked -> onUpdateConfig { it.copy(enableNumbering = checked) } }
                )
            }

            if (config.enableNumbering) {
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = config.headerTemplate,
                    onValueChange = { txt -> onUpdateConfig { it.copy(headerTemplate = txt) } },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Шаблон ({n} — номер, {total} — всего)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(Modifier.height(10.dp))
                AppleSegmentedRow(
                    options = HeaderPosition.entries.map { it.title },
                    selectedIndex = HeaderPosition.entries.indexOf(config.headerPosition),
                    onSelect = { idx ->
                        onUpdateConfig { it.copy(headerPosition = HeaderPosition.entries[idx]) }
                    }
                )
            }
        }

        // 3. Рекламный баннер в каждую часть
        LiquidGlassCard(highlight = config.banner.enabled) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Рекламный баннер в частях", style = MaterialTheme.typography.titleMedium)
                    Text("Показ N раз в каждой нарезанной части", style = MaterialTheme.typography.bodyMedium)
                }
                Switch(
                    checked = config.banner.enabled,
                    onCheckedChange = { checked ->
                        onUpdateConfig { it.copy(banner = it.banner.copy(enabled = checked)) }
                    }
                )
            }

            if (config.banner.enabled) {
                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (config.banner.bannerUri != null) {
                        AsyncImage(
                            model = config.banner.bannerUri,
                            contentDescription = "Баннер",
                            modifier = Modifier
                                .size(64.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(1.dp, AppleBlue, RoundedCornerShape(14.dp))
                        )
                    }

                    FilledTonalButton(
                        onClick = onPickBanner,
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (config.banner.bannerUri == null) "Выбрать баннер" else "Заменить баннер")
                    }
                }

                Spacer(Modifier.height(14.dp))
                Text("Показов за одну часть: ${config.banner.showCountPerClip} раз(а)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                val counts = listOf(1, 2, 3, 4)
                AppleSegmentedRow(
                    options = counts.map { "$it раз" },
                    selectedIndex = counts.indexOf(config.banner.showCountPerClip).let { if (it == -1) 1 else it },
                    onSelect = { idx ->
                        onUpdateConfig { it.copy(banner = it.banner.copy(showCountPerClip = counts[idx])) }
                    }
                )

                Spacer(Modifier.height(14.dp))
                Text(
                    "Длительность одного показа: ${"%.1f".format(config.banner.durationPerShowSec)} сек",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = config.banner.durationPerShowSec,
                    onValueChange = { v ->
                        onUpdateConfig { it.copy(banner = it.banner.copy(durationPerShowSec = (v * 2).roundToInt() / 2f)) }
                    },
                    valueRange = 1.0f..8.0f
                )

                Text(
                    "Размер баннера: ${(config.banner.scalePercent * 100).roundToInt()}% ширины",
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = config.banner.scalePercent,
                    onValueChange = { v ->
                        onUpdateConfig { it.copy(banner = it.banner.copy(scalePercent = v)) }
                    },
                    valueRange = 0.20f..0.80f
                )

                Spacer(Modifier.height(6.dp))
                BannerPositionPreviewGrid(
                    selectedIndex = BannerPosition.entries.indexOf(config.banner.position),
                    showCount = config.banner.showCountPerClip,
                    onSelectPosition = { idx ->
                        onUpdateConfig {
                            it.copy(banner = it.banner.copy(position = BannerPosition.entries[idx]))
                        }
                    }
                )
            }
        }

        // 4. Формат кадра и фишки уникализации
        LiquidGlassCard {
            Text("Формат и фишки", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))

            AppleSegmentedRow(
                options = listOf("9:16 Блюр", "9:16 Кроп", "1:1", "Оригинал"),
                selectedIndex = AspectMode.entries.indexOf(config.aspectMode),
                onSelect = { idx ->
                    onUpdateConfig { it.copy(aspectMode = AspectMode.entries[idx]) }
                }
            )

            Spacer(Modifier.height(14.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Полоска прогресса снизу", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = config.showProgressBar,
                    onCheckedChange = { c -> onUpdateConfig { it.copy(showProgressBar = c) } }
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Отзеркалить видео (уникализация)", style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
                Switch(
                    checked = config.mirrorHorizontal,
                    onCheckedChange = { c -> onUpdateConfig { it.copy(mirrorHorizontal = c) } }
                )
            }

            Spacer(Modifier.height(6.dp))
            Text("Скорость видео: ${"%.2f".format(config.speedMultiplier)}x", style = MaterialTheme.typography.bodyMedium)
            Slider(
                value = config.speedMultiplier,
                onValueChange = { v ->
                    onUpdateConfig { it.copy(speedMultiplier = (v * 20).roundToInt() / 20f) }
                },
                valueRange = 1.0f..1.4f
            )
        }

        Button(
            onClick = onStartRender,
            modifier = Modifier
                .fillMaxWidth()
                .height(58.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AppleBlue)
        ) {
            Icon(Icons.Rounded.MovieCreation, contentDescription = null)
            Spacer(Modifier.width(10.dp))
            Text("Нарезать на $estimatedParts част.", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun ProgressStep(
    title: String,
    subtitle: String,
    progress: Float
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center
    ) {
        LiquidGlassCard(highlight = true) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(CircleShape),
                color = AppleBlue,
                trackColor = Color(0xFF1D2230)
            )
            Spacer(Modifier.height(12.dp))
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
        }
    }
}

@Composable
private fun ResultStep(
    clips: List<OutputClip>,
    onShareClip: (OutputClip) -> Unit,
    onNewProject: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        LiquidGlassCard(highlight = true) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = AppleMint, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text("Готово! Создано частей: ${clips.size}", style = MaterialTheme.typography.titleLarge)
                    Text("Все видео сохранены в Movies/AutoCutter", style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        clips.forEach { clip ->
            LiquidGlassCard(cornerRadius = 20.dp) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Часть #${clip.index}", style = MaterialTheme.typography.titleMedium)
                        Text("Длительность: ${clip.durationSec} сек • MP4", style = MaterialTheme.typography.bodyMedium)
                    }

                    FilledTonalButton(
                        onClick = { onShareClip(clip) },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Отправить")
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        Button(
            onClick = onNewProject,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(containerColor = AppleBlue)
        ) {
            Text("Нарезать новое видео", style = MaterialTheme.typography.labelLarge)
        }

        Spacer(Modifier.height(24.dp))
    }
}
