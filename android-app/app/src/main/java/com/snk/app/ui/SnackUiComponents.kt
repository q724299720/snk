package com.snk.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_NEUTRAL
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.VerdictAmber
import com.snk.app.ui.theme.VerdictAmberBg
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictGreenBg
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.VerdictRedBg
import java.time.Duration
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

val DEFAULT_QUICK_TAGS = listOf(
    "酥脆",
    "不腻",
    "性价比高",
    "太甜",
    "太咸",
    "分量少",
    "踩雷",
    "无限回购",
)

data class CategoryLabelOption(
    val value: String,
    val label: String,
)

val SNACK_CATEGORY_OPTIONS = listOf(
    CategoryLabelOption("snack", "零食"),
    CategoryLabelOption("drink", "饮品"),
    CategoryLabelOption("dessert", "甜品"),
    CategoryLabelOption("meal", "主食"),
    CategoryLabelOption("fruit", "水果"),
)

fun categoryDisplayLabel(raw: String): String {
    val normalized = raw.trim().lowercase()
    if (normalized.isBlank() || normalized == "none" || normalized == "unknown") {
        return "零食"
    }
    return SNACK_CATEGORY_OPTIONS.firstOrNull { it.value == normalized }?.label ?: raw
}

fun verdictDisplayLabel(verdict: String): String = when (verdict) {
    VERDICT_REPURCHASE -> "会回购"
    VERDICT_AVOID -> "避雷"
    else -> "一般"
}

fun verdictForegroundColor(verdict: String): Color = when (verdict) {
    VERDICT_REPURCHASE -> VerdictGreen
    VERDICT_AVOID -> VerdictRed
    else -> VerdictAmber
}

fun verdictBackgroundColor(verdict: String): Color = when (verdict) {
    VERDICT_REPURCHASE -> VerdictGreenBg
    VERDICT_AVOID -> VerdictRedBg
    else -> VerdictAmberBg
}

@Composable
fun VerdictBadge(
    verdict: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(verdictBackgroundColor(verdict))
            .padding(horizontal = 8.dp, vertical = 3.dp),
    ) {
        Text(
            text = verdictDisplayLabel(verdict),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = verdictForegroundColor(verdict),
        )
    }
}

@Composable
fun SnackThumbnail(
    imageUrl: String?,
    contentDescription: String,
    size: Dp = 76.dp,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .clip(shape)
            .background(SoftBeige),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = contentDescription.take(2).ifBlank { "零食" },
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = MutedBrown,
        )
        if (!imageUrl.isNullOrBlank()) {
            AsyncImage(
                model = imageUrl,
                contentDescription = contentDescription,
                modifier = Modifier.size(size),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

fun formatRelativeSnackTime(isoTime: String): String {
    return try {
        val instant = OffsetDateTime.parse(isoTime).toInstant()
        val now = Instant.now()
        val days = Duration.between(instant, now).toDays()
        when {
            days <= 0 -> "今天"
            days == 1L -> "昨天"
            days < 30L -> "${days}天前"
            days < 365L -> "${days / 30}个月前"
            else -> DateTimeFormatter.ofPattern("yyyy-MM-dd")
                .withZone(ZoneId.systemDefault())
                .format(instant)
        }
    } catch (_: Exception) {
        isoTime.replace("T", " ").removeSuffix("Z").take(10)
    }
}

fun formatExactDate(isoTime: String): String {
    return try {
        val instant = OffsetDateTime.parse(isoTime).toInstant()
        DateTimeFormatter.ofPattern("yyyy-MM-dd")
            .withZone(ZoneId.systemDefault())
            .format(instant)
    } catch (_: Exception) {
        isoTime.replace("T", " ").removeSuffix("Z").take(10)
    }
}
