package com.snk.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CallMerge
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.snk.app.SnkApplication
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.record.FoodMergeResult
import com.snk.app.data.record.FoodRecordDeleteResult
import com.snk.app.data.record.FoodRecordHistoryItem
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.data.record.VERDICT_WISHLIST
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.LightMutedBrown
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.StarGold
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictGreenBg
import com.snk.app.ui.theme.VerdictPurple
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
    onMergedToTarget: (Long) -> Unit = { onBack() },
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
    val mergeCandidates = remember(snackGroups, foodItemId) {
        snackGroups.filter { it.foodItemId != foodItemId && it.foodItemId > 0L }
    }

    var recordToDelete by remember { mutableStateOf<FoodRecordHistoryItem?>(null) }
    var actionFeedback by remember { mutableStateOf<String?>(null) }
    var showMergeDialog by remember { mutableStateOf(false) }
    var isMerging by remember { mutableStateOf(false) }
    var viewerImages by remember { mutableStateOf<List<String>>(emptyList()) }
    var viewerStartIndex by remember { mutableIntStateOf(0) }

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
            if (group != null && foodItemId > 0L && mergeCandidates.isNotEmpty()) {
                TextButton(
                    onClick = { showMergeDialog = true },
                    enabled = !isMerging,
                ) {
                    Icon(Icons.Outlined.CallMerge, contentDescription = null, modifier = Modifier.size(16.dp), tint = MutedBrown)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("合并重复", style = MaterialTheme.typography.labelMedium, color = MutedBrown)
                }
            }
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

        val allHeroPhotos = remember(group) {
            group.records.flatMap { r ->
                r.images.map { it.imageUrl }
            }.ifEmpty {
                listOfNotNull(group.displayImageUrl)
            }.distinct()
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
                                modifier = Modifier.clickable(enabled = allHeroPhotos.isNotEmpty()) {
                                    viewerImages = allHeroPhotos
                                    viewerStartIndex = 0
                                },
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
                                        group.foodBarcode?.takeIf { it.isNotBlank() }?.let { append(" · 条码 $it") }
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedBrown,
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    VerdictBadge(verdict = group.latestVerdict)
                                    if (!group.isWishlistOnly) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Outlined.Star, contentDescription = null, tint = StarGold, modifier = Modifier.size(16.dp))
                                            Text(
                                                text = String.format(Locale.US, "%.1f", group.averageRating),
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = EspressoText,
                                            )
                                        }
                                    }
                                    Surface(shape = RoundedCornerShape(10.dp), color = SoftBeige) {
                                        Text(
                                            text = if (group.isWishlistOnly) "种草待买" else "已买 ${group.purchaseCount} 次",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MutedBrown,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                }
                            }
                        }

                        // Smart Price History & Stat Strip (Feature #8)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(SoftBeige)
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                        ) {
                            val statText = buildList {
                                add("最近：${formatRelativeSnackTime(group.latestRecordTime)}")
                                if (group.priceCount >= 2 && group.minPrice != null && group.avgPrice != null) {
                                    val locSuffix = group.minPriceLocation?.let { "($it)" }.orEmpty()
                                    add("最低价 ¥${String.format(Locale.US, "%.1f", group.minPrice)}$locSuffix · 均价 ¥${String.format(Locale.US, "%.1f", group.avgPrice)}")
                                } else if (group.minPrice != null) {
                                    val locSuffix = group.minPriceLocation?.let { "($it)" }.orEmpty()
                                    add("参考价 ¥${String.format(Locale.US, "%.1f", group.minPrice)}$locSuffix")
                                }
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

            // Wishlist quick-convert CTA banner (Feature #5)
            if (group.isWishlistOnly && group.records.isNotEmpty()) {
                item {
                    val wishRecord = group.records.first()
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = VerdictGreenBg,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "买到尝过了？一键转成正式评价",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = VerdictGreen,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = {
                                    onEditRecord(wishRecord.copy(verdict = VERDICT_REPURCHASE, rating = 5))
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = VerdictGreen),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            ) {
                                Text("写评价", style = MaterialTheme.typography.labelMedium)
                            }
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

            actionFeedback?.let { msg ->
                item {
                    Text(text = msg, style = MaterialTheme.typography.bodySmall, color = VerdictRed)
                }
            }

            items(group.records, key = { "detail-record-${it.id}" }) { record ->
                val isLowestPrice = group.priceCount >= 2 &&
                    record.price != null &&
                    group.minPrice != null &&
                    record.price == group.minPrice
                TimelineRecordCard(
                    record = record,
                    isLowestPrice = isLowestPrice,
                    onClickImage = { urls, index ->
                        viewerImages = urls
                        viewerStartIndex = index
                    },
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
                            append("结论：${verdictDisplayLabel(group.latestVerdict)}")
                            if (!group.isWishlistOnly) {
                                append(" · ★ ${String.format(Locale.US, "%.1f", group.averageRating)}（买过 ${group.purchaseCount} 次）")
                            }
                            append('\n')
                            group.minPrice?.let {
                                append("参考最低价：¥${String.format(Locale.US, "%.1f", it)}")
                                group.minPriceLocation?.let { loc -> append("（$loc）") }
                                append('\n')
                            }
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

    // Full-screen zoomable photo lightbox (Feature #2)
    if (viewerImages.isNotEmpty()) {
        FullScreenImageViewerDialog(
            imageUrls = viewerImages,
            initialIndex = viewerStartIndex,
            onDismiss = { viewerImages = emptyList() },
        )
    }

    // Merge duplicate snack picker dialog (Feature #1)
    if (showMergeDialog && group != null) {
        AlertDialog(
            onDismissRequest = { if (!isMerging) showMergeDialog = false },
            title = { Text("合并「${group.foodName}」到...") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "选择一个目标零食，当前 ${group.purchaseCount} 条记录将全部并入目标档案（同款不再重复占两条卡片）。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                    )
                    mergeCandidates.take(8).forEach { target ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SoftBeige,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isMerging) {
                                    val uid = sessionUserId ?: return@clickable
                                    coroutineScope.launch {
                                        isMerging = true
                                        when (
                                            val res = application.container.snackBookRepository.mergeSnacks(
                                                userId = uid,
                                                sourceFoodItemId = foodItemId,
                                                targetFoodItemId = target.foodItemId,
                                            )
                                        ) {
                                            is FoodMergeResult.Success -> {
                                                showMergeDialog = false
                                                onMergedToTarget(target.foodItemId)
                                            }

                                            is FoodMergeResult.Failure -> {
                                                actionFeedback = res.message
                                                showMergeDialog = false
                                            }
                                        }
                                        isMerging = false
                                    }
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = target.foodName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "买过 ${target.purchaseCount} 次 · ${verdictDisplayLabel(target.latestVerdict)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown,
                                    )
                                }
                                Text("选这个", style = MaterialTheme.typography.labelMedium, color = Terracotta, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showMergeDialog = false }, enabled = !isMerging) {
                    Text("取消")
                }
            },
        )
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
                                is FoodRecordDeleteResult.Success -> actionFeedback = null
                                is FoodRecordDeleteResult.Failure -> actionFeedback = res.message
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
    isLowestPrice: Boolean,
    onClickImage: (List<String>, Int) -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.width(16.dp).fillMaxHeight(),
        ) {
            Spacer(modifier = Modifier.height(16.dp))
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(if (record.verdict == VERDICT_WISHLIST) VerdictPurple else Terracotta),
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
                        if (record.verdict == VERDICT_WISHLIST) {
                            VerdictBadge(verdict = VERDICT_WISHLIST)
                        } else {
                            Text(
                                text = "★".repeat(record.rating.coerceIn(1, 5)) + " ${record.rating}分",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = StarGold,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (isLowestPrice) {
                            Surface(shape = RoundedCornerShape(8.dp), color = VerdictGreenBg) {
                                Text(
                                    text = "历史最低",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = VerdictGreen,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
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
                }

                if (record.quickTags.isNotEmpty()) {
                    Text(
                        text = record.quickTags.joinToString(" · "),
                        style = MaterialTheme.typography.labelSmall,
                        color = Terracotta,
                    )
                }

                Text(
                    text = record.comment?.takeIf { it.isNotBlank() } ?: "（无文字备注）",
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (record.comment.isNullOrBlank()) LightMutedBrown else EspressoText,
                )

                // Multi-photo row (tap any photo for full-screen pinch-zoom preview!)
                if (record.images.isNotEmpty()) {
                    val fullUrls = record.images.map { it.imageUrl }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        record.images.forEachIndexed { idx, img ->
                            SnackThumbnail(
                                imageUrl = img.thumbnailUrl ?: img.imageUrl,
                                contentDescription = "${record.foodName} 图${idx + 1}",
                                size = 72.dp,
                                cornerRadius = 12.dp,
                                modifier = Modifier.clickable { onClickImage(fullUrls, idx) },
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val statusLabel = buildString {
                        if (record.id < 0L) append("同步中 · ")
                        append(if (record.isPublic) "公开" else "仅自己")
                    }
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = LightMutedBrown,
                        modifier = Modifier.weight(1f),
                    )
                    if (record.id > 0L) {
                        Text(
                            text = "编辑",
                            style = MaterialTheme.typography.labelMedium,
                            color = Terracotta,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier
                                .clickable(onClick = onEdit)
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                        )
                    }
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
