package com.snk.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.snk.app.SnkApplication
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.record.FoodRecordDeleteResult
import com.snk.app.data.record.FoodRecordHistoryItem
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.LightMutedBrown
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.StarGold
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.WarmCream
import java.util.Locale
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun SnackDetailScreen(
    foodItemId: Long,
    sessionUserId: Long?,
    onBack: () -> Unit,
    onRecordAgain: (FoodSearchItem) -> Unit,
    onEditRecord: (FoodRecordHistoryItem) -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext as SnkApplication
    val coroutineScope = rememberCoroutineScope()

    val snackGroups by remember(sessionUserId) {
        if (sessionUserId == null) flowOf(emptyList())
        else application.container.snackBookRepository.observeSnackGroups(sessionUserId)
    }.collectAsState(initial = emptyList())

    val group = remember(snackGroups, foodItemId) {
        snackGroups.firstOrNull { it.foodItemId == foodItemId }
    }

    var recordToDelete by remember { mutableStateOf<FoodRecordHistoryItem?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .navigationBarsPadding(),
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "返回", tint = EspressoText)
            }
            Text(
                text = "零食档案",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = EspressoText,
                modifier = Modifier.weight(1f),
            )
        }

        if (group == null) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("该零食记录已清空", style = MaterialTheme.typography.titleMedium, color = MutedBrown)
                    OutlinedButton(onClick = onBack) { Text("返回零食本") }
                }
            }
            return
        }

        LazyColumn(
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Hero Summary Card
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            SnackThumbnail(
                                imageUrl = group.displayImageUrl,
                                contentDescription = group.foodName,
                                size = 84.dp,
                                cornerRadius = 16.dp,
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = group.foodName,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Black,
                                    color = EspressoText,
                                )
                                Text(
                                    text = buildString {
                                        group.foodBrand?.takeIf { it.isNotBlank() }?.let { append(it).append(" · ") }
                                        append(categoryDisplayLabel(group.foodCategory))
                                        group.foodSubcategory?.takeIf { it.isNotBlank() }?.let { append(" / ").append(it) }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedBrown,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    VerdictBadge(verdict = group.latestVerdict)
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Outlined.Star, contentDescription = null, tint = StarGold, modifier = Modifier.size(16.dp))
                                        Text(
                                            text = String.format(Locale.US, "%.1f", group.averageRating),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = EspressoText,
                                        )
                                    }
                                    Surface(shape = RoundedCornerShape(10.dp), color = SoftBeige) {
                                        Text(
                                            text = "已买 ${group.purchaseCount} 次",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedBrown,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }
                        // Stat Strip
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SoftBeige)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            val statText = buildList {
                                add("最近购买：${formatRelativeSnackTime(group.latestRecordTime)}")
                                group.commonPrice?.let { add("常见价：¥${String.format(Locale.US, "%.1f", it)}") }
                                if (group.topTags.isNotEmpty()) {
                                    add("标签：${group.topTags.take(3).joinToString(" · ")}")
                                }
                            }.joinToString("  |  ")
                            Text(
                                text = statText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedBrown,
                            )
                        }
                    }
                }
            }

            item {
                Text(
                    text = "我的购买与评价记录",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }

            deleteError?.let { msg ->
                item {
                    Text(text = msg, style = MaterialTheme.typography.bodySmall, color = VerdictRed)
                }
            }

            items(group.records, key = { "detail-record-${it.id}" }) { record ->
                TimelineRecordCard(
                    record = record,
                    onEdit = { onEditRecord(record) },
                    onDelete = { recordToDelete = record },
                )
            }
        }

        // Bottom Sticky Action Bar
        Surface(
            color = CardWhite,
            shadowElevation = 6.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        val shareText = buildString {
                            append("SNK 零食本推荐：${group.foodName}\n")
                            append("结论：${verdictDisplayLabel(group.latestVerdict)} · ★ ${String.format(Locale.US, "%.1f", group.averageRating)}（买过 ${group.purchaseCount} 次）\n")
                            group.latestComment?.let { append("评价：$it\n") }
                        }
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "分享零食卡片"))
                    },
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text("分享卡片", fontWeight = FontWeight.Bold, color = Terracotta)
                }
                Button(
                    onClick = { onRecordAgain(group.toFoodSearchItem()) },
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                    contentPadding = PaddingValues(vertical = 12.dp),
                    modifier = Modifier.weight(1.4f),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("再记一笔", fontWeight = FontWeight.Bold)
                }
            }
        }
    }

    recordToDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { recordToDelete = null },
            title = { Text("确认删除") },
            text = { Text("确定要删除这条 ${formatExactDate(target.recordTime)} 的记录吗？此操作不可撤销。") },
            confirmButton = {
                TextButton(
                    onClick = {
                        coroutineScope.launch {
                            recordToDelete = null
                            when (
                                val res = application.container.snackBookRepository.deleteRecordAndCache(
                                    recordId = target.id,
                                    userId = target.userId,
                                )
                            ) {
                                is FoodRecordDeleteResult.Success -> deleteError = null
                                is FoodRecordDeleteResult.Failure -> deleteError = res.message
                            }
                        }
                    },
                ) {
                    Text("确认删除", color = VerdictRed)
                }
            },
            dismissButton = {
                TextButton(onClick = { recordToDelete = null }) { Text("取消") }
            },
        )
    }
}

@Composable
private fun TimelineRecordCard(
    record: FoodRecordHistoryItem,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Left timeline rail
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(16.dp).fillMaxHeight(),
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(Terracotta),
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .weight(1f)
                    .background(SoftBeige),
            )
        }

        Card(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = formatExactDate(record.recordTime),
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown,
                        )
                        Text(
                            text = "★".repeat(record.rating.coerceIn(1, 5)) + " ${record.rating}分",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = StarGold,
                        )
                    }
                    val priceLoc = buildList {
                        record.price?.let { add("¥${String.format(Locale.US, "%.1f", it)}") }
                        record.location?.takeIf { it.isNotBlank() }?.let { add(it) }
                    }.joinToString(" · ")
                    if (priceLoc.isNotBlank()) {
                        Surface(shape = RoundedCornerShape(10.dp), color = SoftBeige) {
                            Text(
                                text = priceLoc,
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedBrown,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                if (record.quickTags.isNotEmpty()) {
                    Text(
                        text = record.quickTags.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Terracotta,
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = record.comment?.takeIf { it.isNotBlank() } ?: "（无文字备注）",
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (record.comment.isNullOrBlank()) LightMutedBrown else EspressoText,
                        modifier = Modifier.weight(1f),
                    )
                    val recordPhoto = record.images.firstOrNull()?.thumbnailUrl ?: record.images.firstOrNull()?.imageUrl
                    if (!recordPhoto.isNullOrBlank()) {
                        SnackThumbnail(
                            imageUrl = recordPhoto,
                            contentDescription = record.foodName,
                            size = 64.dp,
                            cornerRadius = 12.dp,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (record.isPublic) "公开" else "仅自己",
                        style = MaterialTheme.typography.labelSmall,
                        color = LightMutedBrown,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "编辑",
                        style = MaterialTheme.typography.labelMedium,
                        color = Terracotta,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clickable(onClick = onEdit)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                    Text(
                        text = "删除",
                        style = MaterialTheme.typography.labelMedium,
                        color = MutedBrown,
                        modifier = Modifier
                            .clickable(onClick = onDelete)
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }
    }
}
