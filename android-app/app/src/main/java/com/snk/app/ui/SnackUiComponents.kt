package com.snk.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.data.record.VERDICT_WISHLIST
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.VerdictAmber
import com.snk.app.ui.theme.VerdictAmberBg
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictGreenBg
import com.snk.app.ui.theme.VerdictPurple
import com.snk.app.ui.theme.VerdictPurpleBg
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
    VERDICT_WISHLIST -> "想买"
    else -> "一般"
}

fun verdictForegroundColor(verdict: String): Color = when (verdict) {
    VERDICT_REPURCHASE -> VerdictGreen
    VERDICT_AVOID -> VerdictRed
    VERDICT_WISHLIST -> VerdictPurple
    else -> VerdictAmber
}

fun verdictBackgroundColor(verdict: String): Color = when (verdict) {
    VERDICT_REPURCHASE -> VerdictGreenBg
    VERDICT_AVOID -> VerdictRedBg
    VERDICT_WISHLIST -> VerdictPurpleBg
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

@Composable
fun FullScreenImageViewerDialog(
    imageUrls: List<String>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit,
) {
    if (imageUrls.isEmpty()) return
    var currentIndex by remember(imageUrls, initialIndex) {
        mutableIntStateOf(initialIndex.coerceIn(0, imageUrls.lastIndex))
    }
    var scale by remember(currentIndex) { mutableFloatStateOf(1f) }
    var offset by remember(currentIndex) { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .pointerInput(currentIndex) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val newScale = (scale * zoom).coerceIn(1f, 4f)
                        scale = newScale
                        offset = if (newScale > 1f) offset + pan else Offset.Zero
                    }
                },
        ) {
            AsyncImage(
                model = imageUrls[currentIndex],
                contentDescription = "大图预览",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offset.x,
                        translationY = offset.y,
                    )
                    .clickable {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            onDismiss()
                        }
                    },
            )

            // Top bar with close + page indicator
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.55f),
                ) {
                    Text(
                        text = "${currentIndex + 1} / ${imageUrls.size} · 双指可缩放",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                ) {
                    Icon(Icons.Outlined.Close, contentDescription = "关闭预览", tint = Color.White)
                }
            }

            // Left / right switchers for multi-photo records
            if (imageUrls.size > 1) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        enabled = currentIndex > 0,
                        onClick = { currentIndex-- },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (currentIndex > 0) 0.25f else 0.08f)),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "上一张", tint = Color.White)
                    }
                    IconButton(
                        enabled = currentIndex < imageUrls.lastIndex,
                        onClick = { currentIndex++ },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = if (currentIndex < imageUrls.lastIndex) 0.25f else 0.08f)),
                    ) {
                        Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "下一张", tint = Color.White)
                    }
                }
            }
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
