package com.snk.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.snk.app.SnkApplication
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.record.FoodRecordComment
import com.snk.app.data.record.FoodRecordCommentCreateResult
import com.snk.app.data.record.FoodRecordCommentsResult
import com.snk.app.data.record.FoodRecordHistoryItem
import com.snk.app.data.record.FoodRecordHistoryResult
import com.snk.app.data.record.toFoodSearchItem
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.LightMutedBrown
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.StarGold
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.WarmCream
import kotlinx.coroutines.launch

@Composable
fun DiscoverScreen(
    sessionUserId: Long?,
    onQuickRecordFood: (FoodSearchItem) -> Unit,
) {
    val application = LocalContext.current.applicationContext as SnkApplication
    var refreshToken by remember { mutableIntStateOf(0) }
    var state by remember { mutableStateOf<FoodRecordHistoryResult?>(null) }
    var isLoading by remember { mutableStateOf(false) }

    LaunchedEffect(refreshToken) {
        isLoading = true
        state = application.container.foodRecordRepository.listPublicRecords(limit = 15)
        isLoading = false
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "发现",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Black,
                        color = EspressoText,
                    )
                    Text(
                        text = "大家主动公开的零食评价",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                    )
                }
                IconButton(onClick = { refreshToken++ }, enabled = !isLoading) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = "刷新公开分享",
                        tint = if (isLoading) LightMutedBrown else MutedBrown,
                    )
                }
            }
        }

        when (val result = state) {
            null -> item {
                Text("正在加载公开分享...", style = MaterialTheme.typography.bodyMedium, color = MutedBrown)
            }

            is FoodRecordHistoryResult.Failure -> item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardWhite),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(result.message, style = MaterialTheme.typography.bodySmall, color = VerdictRed)
                        OutlinedButton(onClick = { refreshToken++ }) { Text("重试") }
                    }
                }
            }

            is FoodRecordHistoryResult.Success -> {
                if (result.items.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = CardWhite),
                        ) {
                            Text(
                                text = "暂无公开分享。记一笔时在「更多信息」里打开公开开关后就会展示在这里。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedBrown,
                                modifier = Modifier.padding(18.dp),
                            )
                        }
                    }
                } else {
                    items(result.items, key = { "discover-${it.id}" }) { record ->
                        DiscoverRecordCard(
                            record = record,
                            sessionUserId = sessionUserId,
                            onQuickRecord = { onQuickRecordFood(record.toFoodSearchItem()) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiscoverRecordCard(
    record: FoodRecordHistoryItem,
    sessionUserId: Long?,
    onQuickRecord: () -> Unit,
) {
    val application = LocalContext.current.applicationContext as SnkApplication
    val coroutineScope = rememberCoroutineScope()
    var likeState by remember(record.id, record.likeCount) {
        mutableStateOf(RecordLikeUiState(likeCount = record.likeCount))
    }
    var isLiking by remember(record.id) { mutableStateOf(false) }

    // Lazy-load comments only when user expands them (eliminates eager N+1 request storm!)
    var commentsExpanded by remember(record.id) { mutableStateOf(false) }
    var commentsLoaded by remember(record.id) { mutableStateOf(false) }
    var comments by remember(record.id) { mutableStateOf<List<FoodRecordComment>>(emptyList()) }
    var commentInput by remember(record.id) { mutableStateOf("") }
    var commentStatus by remember(record.id) { mutableStateOf<String?>(null) }
    val commentValidation = validatePublicRecordCommentForUi(commentInput)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SnackThumbnail(
                    imageUrl = record.displayImageUrl,
                    contentDescription = record.foodName,
                    size = 68.dp,
                    cornerRadius = 14.dp,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = record.foodName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EspressoText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                        )
                        VerdictBadge(verdict = record.verdict)
                    }
                    Text(
                        text = "★ ${record.rating} 分 · ${categoryDisplayLabel(record.foodCategory)} · ${formatRelativeSnackTime(record.recordTime)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                    )
                    record.comment?.takeIf { it.isNotBlank() }?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodyMedium,
                            color = EspressoText,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            if (!commentsExpanded && !record.latestComment.isNullOrBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SoftBeige, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "最新评论：${record.latestComment}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable(enabled = !isLiking) {
                            coroutineScope.launch {
                                isLiking = true
                                likeState = likeState.afterLikeResult(
                                    application.container.foodRecordRepository.likeRecord(record.id),
                                )
                                isLiking = false
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ThumbUp,
                            contentDescription = "点赞",
                            tint = Terracotta,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = "${likeState.likeCount}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown,
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.clickable {
                            commentsExpanded = !commentsExpanded
                            if (commentsExpanded && !commentsLoaded) {
                                coroutineScope.launch {
                                    when (
                                        val res = application.container.foodRecordRepository.listRecordComments(
                                            recordId = record.id,
                                            limit = 5,
                                        )
                                    ) {
                                        is FoodRecordCommentsResult.Success -> {
                                            comments = res.comments
                                            commentsLoaded = true
                                            commentStatus = null
                                        }

                                        is FoodRecordCommentsResult.Failure -> {
                                            commentStatus = res.message
                                        }
                                    }
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ChatBubbleOutline,
                            contentDescription = "评论",
                            tint = MutedBrown,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = if (record.commentCount > 0) "评论 (${record.commentCount})" else "评论",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown,
                        )
                    }
                }

                OutlinedButton(
                    onClick = onQuickRecord,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                ) {
                    Text("我也记一笔", style = MaterialTheme.typography.labelSmall, color = EspressoText)
                }
            }

            AnimatedVisibility(visible = commentsExpanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    HorizontalDivider()
                    if (comments.isEmpty()) {
                        Text(
                            text = commentStatus ?: "暂无评论，来写第一条吧",
                            style = MaterialTheme.typography.bodySmall,
                            color = LightMutedBrown,
                        )
                    } else {
                        comments.forEach { c ->
                            Text(text = c.content, style = MaterialTheme.typography.bodySmall, color = EspressoText)
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        OutlinedTextField(
                            value = commentInput,
                            onValueChange = { commentInput = it },
                            modifier = Modifier.weight(1f),
                            placeholder = { Text("写一句评论...") },
                            singleLine = true,
                            isError = commentValidation.hasError,
                            shape = RoundedCornerShape(14.dp),
                        )
                        Button(
                            onClick = {
                                val userId = sessionUserId ?: return@Button
                                coroutineScope.launch {
                                    when (
                                        val res = application.container.foodRecordRepository.createRecordComment(
                                            recordId = record.id,
                                            userId = userId,
                                            content = commentInput.trim(),
                                        )
                                    ) {
                                        is FoodRecordCommentCreateResult.Success -> {
                                            comments = listOf(res.comment) + comments
                                            commentInput = ""
                                            commentStatus = null
                                        }

                                        is FoodRecordCommentCreateResult.Failure -> {
                                            commentStatus = res.message
                                        }
                                    }
                                }
                            },
                            enabled = sessionUserId != null && commentInput.isNotBlank() && !commentValidation.hasError,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        ) {
                            Text("发送")
                        }
                    }
                }
            }
        }
    }
}
