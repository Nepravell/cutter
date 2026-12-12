package com.autocutter.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.autocutter.app.ui.theme.*

/**
 * Карточка в стиле Liquid Glass (Apple iOS 26 / macOS) с мягким MD3-контейнером
 * и световым бликом по верхней кромке.
 */
@Composable
fun LiquidGlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 26.dp,
    highlight: Boolean = false,
    content: @Composable ColumnScope.() -> Unit
) {
    val shape = RoundedCornerShape(cornerRadius)
    val bgBrush = if (highlight) {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1F2A44).copy(alpha = 0.82f),
                Color(0xFF131620).copy(alpha = 0.88f)
            )
        )
    } else {
        Brush.verticalGradient(
            colors = listOf(
                Color(0xFF1C1F2B).copy(alpha = 0.78f),
                Color(0xFF12141C).copy(alpha = 0.86f)
            )
        )
    }

    val borderBrush = Brush.verticalGradient(
        colors = listOf(
            if (highlight) AppleBlue.copy(alpha = 0.65f) else GlassStrokeLight,
            GlassStrokeDim
        )
    )

    Column(
        modifier = modifier
            .clip(shape)
            .background(bgBrush)
            .border(BorderStroke(1.dp, borderBrush), shape)
            .padding(18.dp),
        content = content
    )
}

/**
 * Сегментированный переключатель в стиле iOS Segmented Control + MD3 Pill
 */
@Composable
fun AppleSegmentedRow(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFF0D0F15).copy(alpha = 0.85f))
            .border(1.dp, GlassStrokeDim, RoundedCornerShape(16.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) {
                            Brush.horizontalGradient(listOf(AppleBlue, AppleIndigo))
                        } else {
                            Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent))
                        }
                    )
                    .clickable { onSelect(index) }
                    .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = if (selected) Color.White else TextSecondary
                )
            }
        }
    }
}

/**
 * Интерактивная сетка выбора позиции баннера с живым превью кадра 9:16
 */
@Composable
fun BannerPositionPreviewGrid(
    selectedIndex: Int,
    showCount: Int,
    onSelectPosition: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 7 позиций: 3 сверху, 1 центр, 3 снизу
    val gridRows = listOf(
        listOf(0 to "Лев", 1 to "Центр", 2 to "Прав"),
        listOf(-1 to "", 3 to "Центр", -1 to ""),
        listOf(4 to "Лев", 5 to "Центр", 6 to "Прав")
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF0B0D12))
            .border(1.dp, GlassStrokeLight, RoundedCornerShape(22.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Позиция баннера в кадре",
                style = MaterialTheme.typography.titleMedium
            )
            Surface(
                shape = CircleShape,
                color = AppleBlue.copy(alpha = 0.2f),
                border = BorderStroke(1.dp, AppleBlue.copy(alpha = 0.5f))
            ) {
                Text(
                    text = "${showCount}x за часть",
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = AppleBlue
                )
            }
        }

        gridRows.forEach { row ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                row.forEach { (posIndex, label) ->
                    if (posIndex == -1) {
                        Spacer(modifier = Modifier.weight(1f))
                    } else {
                        val isSelected = selectedIndex == posIndex
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (isSelected) AppleBlue.copy(alpha = 0.28f)
                                    else Color(0xFF171A24)
                                )
                                .border(
                                    width = if (isSelected) 1.5.dp else 1.dp,
                                    color = if (isSelected) AppleBlue else GlassStrokeDim,
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { onSelectPosition(posIndex) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (isSelected) "● $label" else label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isSelected) Color.White else TextSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
