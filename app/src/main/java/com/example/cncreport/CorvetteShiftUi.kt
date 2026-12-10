package com.example.cncreport

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Assignment
import androidx.compose.material.icons.automirrored.outlined.Chat
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

object CorvettePalette {
    val DeepBgTop = Color(0xFF0A111D)
    val DeepBgBottom = Color(0xFF070C15)
    val CardBg = Color(0xFF101928)
    val CardBgElevated = Color(0xFF152236)
    val BorderSubtle = Color(0xFF1E2D44)
    val DividerSubtle = Color(0xFF24344D)

    val ElectricBlue = Color(0xFF2196F3)
    val ElectricBlueBright = Color(0xFF38A8FF)
    val ElectricBlueDeep = Color(0xFF1266C2)
    val ElectricBlueTrack = Color(0xFF19283E)

    val AmberGold = Color(0xFFF5A623)
    val AmberGoldLight = Color(0xFFFFCA57)
    val AmberGoldDark = Color(0xFF7A4B12)
    val AmberCardBg = Color(0xFF231B14)

    val EmeraldGreen = Color(0xFF2ED573)
    val BadgeRed = Color(0xFFE53935)

    val TextPrimary = Color(0xFFF4F7FB)
    val TextSecondary = Color(0xFF8C9BB0)
    val TextMuted = Color(0xFF63738A)
}

data class CorvetteJournalItemUi(
    val timeOrDate: String,
    val title: String,
    val valueText: String,
    val accentColor: Color,
    val isCompletedCheck: Boolean = false
)

@Composable
fun CorvetteTopHeader(
    title: String = "DS300",
    subtitle: String = "Цех ЧПУ",
    partsCount: Int = 0,
    isBrigadierUnlocked: Boolean = false,
    onSettingsClick: () -> Unit = {},
    onPartsCatalogClick: () -> Unit = {},
    onTitleLongOrClick: () -> Unit = {},
    onBrigadierClick: () -> Unit = {}
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onSettingsClick),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Settings,
                    contentDescription = "Настройки",
                    tint = CorvettePalette.ElectricBlueBright,
                    modifier = Modifier.size(32.dp)
                )
            }

            Column(
                modifier = Modifier.clickable(onClick = onTitleLongOrClick)
            ) {
                Text(
                    text = title,
                    color = CorvettePalette.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    color = CorvettePalette.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        // Кнопка «База деталей» в центральной зоне шапки
        Surface(
            onClick = onPartsCatalogClick,
            shape = RoundedCornerShape(14.dp),
            color = CorvettePalette.CardBgElevated,
            border = BorderStroke(
                width = 1.dp,
                color = CorvettePalette.ElectricBlueBright.copy(alpha = 0.65f)
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = "База деталей",
                    tint = CorvettePalette.ElectricBlueBright,
                    modifier = Modifier.size(19.dp)
                )
                Column {
                    Text(
                        text = "База деталей",
                        color = CorvettePalette.TextPrimary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = "$partsCount поз.",
                        color = CorvettePalette.ElectricBlueBright,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }

        Surface(
            onClick = onBrigadierClick,
            shape = RoundedCornerShape(14.dp),
            color = if (isBrigadierUnlocked) {
                Color(0xFF282015)
            } else {
                Color(0xFF191716)
            },
            border = BorderStroke(
                width = 1.dp,
                color = if (isBrigadierUnlocked) {
                    CorvettePalette.AmberGold
                } else {
                    CorvettePalette.AmberGoldDark
                }
            )
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Бригадир",
                    tint = CorvettePalette.AmberGold,
                    modifier = Modifier.size(20.dp)
                )
                Column {
                    Text(
                        text = "Бригадир",
                        color = CorvettePalette.AmberGoldLight,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                    Text(
                        text = if (isBrigadierUnlocked) "АКТИВЕН" else "PIN: ****",
                        color = if (isBrigadierUnlocked) {
                            CorvettePalette.EmeraldGreen
                        } else {
                            CorvettePalette.AmberGold
                        },
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CorvetteShiftStatusStrip(
    statusTitle: String = "Смена активна",
    shiftScheduleText: String = "19:00 – 07:00",
    dateText: String,
    onClick: () -> Unit = {}
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = CorvettePalette.CardBg,
        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(CorvettePalette.EmeraldGreen)
                )
                Column {
                    Text(
                        text = statusTitle,
                        color = CorvettePalette.EmeraldGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = shiftScheduleText,
                        color = CorvettePalette.TextSecondary,
                        fontSize = 12.sp
                    )
                }
            }

            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height(28.dp)
                    .background(CorvettePalette.DividerSubtle)
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = CorvettePalette.ElectricBlueBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = dateText,
                    color = CorvettePalette.TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun CorvetteMonthlyProductionCard(
    title: String = "Производство за месяц",
    progressPercent: Int,
    planSubtitle: String,
    doneValueText: String,
    doneLabel: String = "Сделано",
    remainingValueText: String,
    remainingLabel: String = "До плана",
    onClick: () -> Unit = {}
) {
    val clampedPercent = progressPercent.coerceIn(0, 100)
    val sweepAngle = 360f * (clampedPercent / 100f)

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = CorvettePalette.CardBg,
        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.BarChart,
                    contentDescription = null,
                    tint = CorvettePalette.ElectricBlueBright,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = title,
                    color = CorvettePalette.TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier.size(126.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeWidth = 11.dp.toPx()
                        val inset = strokeWidth / 2f
                        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)

                        drawArc(
                            color = CorvettePalette.ElectricBlueTrack,
                            startAngle = -90f,
                            sweepAngle = 360f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )

                        drawArc(
                            brush = Brush.sweepGradient(
                                listOf(
                                    CorvettePalette.ElectricBlueDeep,
                                    CorvettePalette.ElectricBlueBright,
                                    CorvettePalette.ElectricBlue
                                )
                            ),
                            startAngle = -90f,
                            sweepAngle = sweepAngle,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "$progressPercent%",
                            color = CorvettePalette.TextPrimary,
                            fontSize = 27.sp,
                            fontWeight = FontWeight.Bold,
                            lineHeight = 29.sp
                        )
                        Text(
                            text = planSubtitle,
                            color = CorvettePalette.TextSecondary,
                            fontSize = 10.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doneValueText,
                                color = CorvettePalette.TextPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = doneLabel,
                                color = CorvettePalette.TextSecondary,
                                fontSize = 12.sp
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(38.dp)
                                .background(CorvettePalette.DividerSubtle)
                        )

                        Column(
                            modifier = Modifier
                                .weight(0.9f)
                                .padding(start = 12.dp)
                        ) {
                            Text(
                                text = remainingValueText,
                                color = CorvettePalette.TextPrimary,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = remainingLabel,
                                color = CorvettePalette.TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { clampedPercent / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp)),
                        color = CorvettePalette.ElectricBlueBright,
                        trackColor = CorvettePalette.ElectricBlueTrack
                    )
                }
            }
        }
    }
}

@Composable
fun CorvetteResetupsAndBonusRow(
    resetupsHours: Double,
    resetupsNormHours: Double = 15.0,
    bonusHeadlineText: String,
    bonusDeltaText: String,
    onResetupsClick: () -> Unit = {},
    onBonusClick: () -> Unit = {}
) {
    val resetupFraction = if (resetupsNormHours > 0.0) {
        (resetupsHours / resetupsNormHours).toFloat().coerceIn(0f, 1f)
    } else 0f

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            onClick = onResetupsClick,
            shape = RoundedCornerShape(18.dp),
            color = CorvettePalette.CardBg,
            border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Build,
                        contentDescription = null,
                        tint = CorvettePalette.ElectricBlueBright,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Переналадки",
                        color = CorvettePalette.TextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = String.format(Locale.US, "%.1f", resetupsHours),
                        color = CorvettePalette.TextPrimary,
                        fontSize = 26.sp,
                        fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "ч",
                        color = CorvettePalette.TextSecondary,
                        fontSize = 15.sp,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                }

                Text(
                    text = "/ ${String.format(Locale.US, "%.0f", resetupsNormHours)} ч (норма)",
                    color = CorvettePalette.TextSecondary,
                    fontSize = 12.sp
                )

                LinearProgressIndicator(
                    progress = { resetupFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(999.dp)),
                    color = CorvettePalette.ElectricBlueBright,
                    trackColor = CorvettePalette.ElectricBlueTrack
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = CorvettePalette.AmberCardBg,
            border = BorderStroke(1.dp, CorvettePalette.AmberGoldDark),
            modifier = Modifier.weight(1.1f)
        ) {
            Box(
                modifier = Modifier
                    .background(
                        Brush.radialGradient(
                            colors = listOf(
                                Color(0x3DF5A623),
                                Color(0x14F5A623),
                                Color.Transparent
                            )
                        )
                    )
                    .padding(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = null,
                                tint = CorvettePalette.AmberGold,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Бонус",
                                color = CorvettePalette.AmberGoldLight,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = CorvettePalette.AmberGold,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Text(
                        text = bonusHeadlineText,
                        color = CorvettePalette.TextPrimary,
                        fontSize = 25.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )

                    Text(
                        text = bonusDeltaText,
                        color = CorvettePalette.EmeraldGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
fun CorvetteShiftJournalCard(
    items: List<CorvetteJournalItemUi>,
    emptyText: String = "Записей за месяц пока нет",
    onAllEventsClick: () -> Unit = {},
    onItemClick: (Int) -> Unit = {}
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = CorvettePalette.CardBg,
        border = BorderStroke(1.dp, CorvettePalette.BorderSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.Assignment,
                        contentDescription = null,
                        tint = CorvettePalette.ElectricBlueBright,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "Журнал смены",
                        color = CorvettePalette.TextPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable(onClick = onAllEventsClick)
                ) {
                    Text(
                        text = "Все события",
                        color = CorvettePalette.ElectricBlueBright,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        tint = CorvettePalette.ElectricBlueBright,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (items.isEmpty()) {
                Text(
                    text = emptyText,
                    color = CorvettePalette.TextSecondary,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(vertical = 8.dp)
                )
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    items.forEachIndexed { idx, item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onItemClick(idx) },
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = item.timeOrDate,
                                color = CorvettePalette.TextSecondary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                modifier = Modifier.width(42.dp)
                            )

                            if (item.isCompletedCheck) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = CorvettePalette.EmeraldGreen,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(item.accentColor)
                                )
                            }

                            Text(
                                text = item.title,
                                color = CorvettePalette.TextPrimary,
                                fontSize = 13.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )

                            Text(
                                text = item.valueText,
                                color = item.accentColor,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CorvetteCatalogButton(
    partsCount: Int,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = CorvettePalette.CardBg,
        border = BorderStroke(1.dp, CorvettePalette.ElectricBlueBright.copy(alpha = 0.75f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xFF132642),
                            Color(0xFF193257),
                            Color(0xFF12233C)
                        )
                    )
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Spacer(Modifier.width(24.dp))
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Inventory2,
                            contentDescription = null,
                            tint = CorvettePalette.AmberGoldLight,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "База деталей",
                            color = CorvettePalette.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Text(
                        text = "Позиций в каталоге: $partsCount",
                        color = CorvettePalette.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = CorvettePalette.ElectricBlueBright,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
    }
}

@Composable
fun CorvetteBottomNavigationBar(
    selectedTab: Int,
    unreadChatCount: Int = 0,
    onSelectTab: (Int) -> Unit
) {
    data class NavItem(val label: String, val icon: ImageVector, val badge: Int = 0)

    val items = listOf(
        NavItem("Смена", Icons.Default.Home),
        NavItem("Премия", Icons.Default.EmojiEvents),
        NavItem("Чат", Icons.AutoMirrored.Outlined.Chat, unreadChatCount),
        NavItem("Отчёты", Icons.Default.BarChart)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0A111D))
            .navigationBarsPadding()
    ) {
        HorizontalDivider(color = CorvettePalette.BorderSubtle, thickness = 1.dp)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = selectedTab == index
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize()
                        .background(
                            if (isSelected) {
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x332196F3),
                                        Color(0x0D2196F3)
                                    )
                                )
                            } else {
                                Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                            }
                        )
                        .clickable { onSelectTab(index) },
                    contentAlignment = Alignment.Center
                ) {
                    if (isSelected) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth(0.75f)
                                .height(2.5.dp)
                                .background(CorvettePalette.ElectricBlueBright)
                        )
                    }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (isSelected) {
                                    CorvettePalette.ElectricBlueBright
                                } else {
                                    CorvettePalette.TextSecondary
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            if (item.badge > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .offset(x = 7.dp, y = (-4).dp)
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(CorvettePalette.BadgeRed),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.badge > 9) "9+" else item.badge.toString(),
                                        color = Color.White,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        lineHeight = 10.sp
                                    )
                                }
                            }
                        }

                        Text(
                            text = item.label,
                            color = if (isSelected) {
                                CorvettePalette.ElectricBlueBright
                            } else {
                                CorvettePalette.TextSecondary
                            },
                            fontSize = 11.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CorvetteGlowingPlanOrbScreen(
    appTitle: String = "DS300",
    monthTitle: String,
    planPercent: Int,
    normHours: Double,
    planHours: Double,
    onOrbClick: () -> Unit
) {
    val infiniteTransition = rememberInfiniteTransition(label = "corvette_orb")
    val orbScale by infiniteTransition.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse_scale"
    )
    val auraScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "aura_pulse_scale"
    )
    val orbitAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbit_angle"
    )

    val animatedFraction by animateFloatAsState(
        targetValue = (planPercent.coerceIn(0, 100)) / 100f,
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "orb_fraction"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        CorvettePalette.DeepBgTop,
                        Color(0xFF091324),
                        CorvettePalette.DeepBgBottom
                    )
                )
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onOrbClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Text(
                text = appTitle,
                color = CorvettePalette.ElectricBlueBright,
                fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.5.sp
            )

            Text(
                text = monthTitle,
                color = CorvettePalette.TextSecondary,
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .size(230.dp)
                    .graphicsLayer {
                        scaleX = orbScale
                        scaleY = orbScale
                    },
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val centerOffset = Offset(size.width / 2f, size.height / 2f)
                    val baseRadius = (size.minDimension / 2f) - 18.dp.toPx()

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                CorvettePalette.ElectricBlue.copy(alpha = 0.28f),
                                CorvettePalette.AmberGold.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = centerOffset,
                            radius = baseRadius * 1.20f * auraScale
                        ),
                        radius = baseRadius * 1.20f * auraScale,
                        center = centerOffset
                    )

                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color(0xFF13243E),
                                CorvettePalette.CardBg,
                                CorvettePalette.DeepBgBottom
                            ),
                            center = centerOffset,
                            radius = baseRadius
                        ),
                        radius = baseRadius,
                        center = centerOffset
                    )

                    val strokeWidth = 12.dp.toPx()
                    val arcSize = Size(baseRadius * 2f, baseRadius * 2f)
                    val topLeft = Offset(
                        centerOffset.x - baseRadius,
                        centerOffset.y - baseRadius
                    )

                    drawArc(
                        color = CorvettePalette.ElectricBlueTrack,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    val sweep = (360f * animatedFraction).coerceAtLeast(if (planPercent > 0) 10f else 0f)
                    if (sweep > 0f) {
                        drawArc(
                            brush = Brush.sweepGradient(
                                colors = listOf(
                                    CorvettePalette.ElectricBlueBright,
                                    CorvettePalette.AmberGoldLight,
                                    CorvettePalette.AmberGold,
                                    CorvettePalette.ElectricBlueBright
                                ),
                                center = centerOffset
                            ),
                            startAngle = -90f,
                            sweepAngle = sweep,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                        )
                    }

                    rotate(degrees = orbitAngle, pivot = centerOffset) {
                        drawCircle(
                            color = CorvettePalette.AmberGoldLight.copy(alpha = 0.85f),
                            radius = 4.8.dp.toPx(),
                            center = Offset(centerOffset.x, centerOffset.y - baseRadius - 9.dp.toPx())
                        )
                    }
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "$planPercent%",
                        color = CorvettePalette.AmberGoldLight,
                        fontSize = 40.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 42.sp
                    )
                    Text(
                        text = "${String.format(Locale.US, "%.1f", normHours)} / ${String.format(Locale.US, "%.0f", planHours)} н/ч",
                        color = CorvettePalette.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "Нажмите, чтобы перейти к сводке",
                color = CorvettePalette.TextSecondary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center
            )
        }
    }
}