package com.autocutter.app.model

import android.net.Uri
import java.io.File

enum class AppStep {
    SOURCE_INPUT,       // Шаг 1: Ссылка или галерея
    DOWNLOADING,        // Загрузка видео
    CONFIRM_ACTION,     // Шаг 2: Вопрос "Нарезать видео на части?"
    EDITOR_CONFIG,      // Шаг 3: Настройки нарезки + Рекламный баннер
    PROCESSING,         // Шаг 4: Рендеринг частей
    RESULT              // Шаг 5: Готовые части в галерее
}

enum class AspectMode(val title: String, val subtitle: String) {
    VERTICAL_BLUR("9:16 Размытие", "Вертикальный + размытый фон"),
    VERTICAL_CROP("9:16 Кроп", "Заполнение во весь экран"),
    SQUARE("1:1 Квадрат", "Для постов и ленты"),
    ORIGINAL("Оригинал", "Без изменения пропорций")
}

enum class HeaderPosition(val title: String) {
    TOP("Сверху"),
    BOTTOM("Снизу")
}

enum class BannerPosition(val title: String, val xExpr: String, val yExpr: String) {
    TOP_LEFT("Сверху слева", "36", "140"),
    TOP_CENTER("Сверху по центру", "(W-w)/2", "140"),
    TOP_RIGHT("Сверху справа", "W-w-36", "140"),
    CENTER("По центру", "(W-w)/2", "(H-h)/2"),
    BOTTOM_LEFT("Снизу слева", "36", "H-h-180"),
    BOTTOM_CENTER("Снизу по центру", "(W-w)/2", "H-h-180"),
    BOTTOM_RIGHT("Снизу справа", "W-w-36", "H-h-180")
}

data class BannerConfig(
    val enabled: Boolean = false,
    val bannerUri: Uri? = null,
    val bannerLocalPath: String? = null,
    val showCountPerClip: Int = 2,          // Сколько раз показать за одну часть (по умолчанию 2)
    val durationPerShowSec: Float = 3.0f,   // Длительность каждого показа в секундах
    val position: BannerPosition = BannerPosition.BOTTOM_CENTER,
    val scalePercent: Float = 0.38f         // Ширина баннера относительно ширины кадра (38%)
)

data class CutConfig(
    val clipDurationSec: Int = 30,
    val aspectMode: AspectMode = AspectMode.VERTICAL_BLUR,
    val enableNumbering: Boolean = true,
    val headerTemplate: String = "Часть {n}",
    val headerPosition: HeaderPosition = HeaderPosition.TOP,
    val headerTextColor: String = "white",
    val headerBgColor: String = "black@0.65",
    val speedMultiplier: Float = 1.0f,
    val mirrorHorizontal: Boolean = false,
    val showProgressBar: Boolean = true,
    val banner: BannerConfig = BannerConfig()
)

data class OutputClip(
    val index: Int,
    val file: File,
    val durationSec: Int
)
