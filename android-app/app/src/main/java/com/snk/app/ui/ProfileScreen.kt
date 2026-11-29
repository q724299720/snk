package com.snk.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.snk.app.SnkApplication
import com.snk.app.data.draft.DraftSyncStatus
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.WarmCream
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    sessionState: SessionUiState,
    onRetry: () -> Unit,
    isSyncing: Boolean = false,
    syncStatusText: String? = null,
    onForceFullSync: () -> Unit = {},
) {
    val application = LocalContext.current.applicationContext as SnkApplication
    val coroutineScope = rememberCoroutineScope()
    val sessionUserId = sessionState.userIdOrNull()

    val snackGroups by remember(sessionUserId) {
        if (sessionUserId == null) flowOf(emptyList())
        else application.container.snackBookRepository.observeSnackGroups(sessionUserId)
    }.collectAsState(initial = emptyList())

    val drafts by application.container.draftRecordRepository
        .observeDrafts()
        .collectAsState(initial = emptyList())
    val pendingDrafts = remember(drafts) {
        drafts.filter { it.syncStatus != DraftSyncStatus.SYNCED }
    }
    val hasSyncedDrafts = remember(drafts) {
        drafts.any { it.syncStatus == DraftSyncStatus.SYNCED }
    }

    val totalRecords = remember(snackGroups) { snackGroups.sumOf { it.purchaseCount } }
    val repurchaseCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_REPURCHASE } }
    val avoidCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_AVOID } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text(
                text = "我的",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Black,
                color = EspressoText,
            )
        }

        // Personal Snack Statistics Summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Text(
                        text = "我的零食档案统计",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EspressoText,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        StatMetricBox(label = "买过零食", value = "${snackGroups.size}", color = EspressoText)
                        StatMetricBox(label = "累计记录", value = "$totalRecords", color = Terracotta)
                        StatMetricBox(label = "会回购", value = "$repurchaseCount", color = VerdictGreen)
                        StatMetricBox(label = "已避雷", value = "$avoidCount", color = VerdictRed)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = syncStatusText ?: if (isSyncing) "正在同步云端..." else "本地缓存已就绪，离线也能秒查",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown,
                            modifier = Modifier.weight(1f),
                        )
                        OutlinedButton(
                            onClick = onForceFullSync,
                            enabled = !isSyncing && sessionUserId != null,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text(if (isSyncing) "同步中..." else "立即同步", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Offline Drafts Queue Section (previously a separate bottom tab)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "离线草稿箱 (${pendingDrafts.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                )
                if (hasSyncedDrafts) {
                    TextButton(
                        onClick = {
                            coroutineScope.launch {
                                application.container.draftRecordRepository.deleteAllSynced()
                            }
                        },
                    ) {
                        Text("清理已同步", style = MaterialTheme.typography.labelSmall, color = MutedBrown)
                    }
                }
            }
        }

        if (pendingDrafts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = SoftBeige),
                ) {
                    Text(
                        text = "当前没有待上传的离线草稿，所有记录均已安全同步。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        } else {
            items(pendingDrafts, key = { "profile-draft-${it.id}" }) { draft ->
                DraftItemCard(
                    draft = draft,
                    onRetry = {
                        coroutineScope.launch {
                            application.container.draftRecordRepository.requestRetry(draft.id)
                            application.container.scheduleDraftRetry(draft.id)
                        }
                    },
                    onDelete = {
                        coroutineScope.launch {
                            application.container.draftRecordRepository.deleteDraft(draft.id)
                        }
                    },
                )
            }
        }

        // Anonymous Session Status Card
        item {
            SessionStatusCard(
                sessionState = sessionState,
                onRetry = onRetry,
            )
        }
    }
}

@Composable
private fun StatMetricBox(
    label: String,
    value: String,
    color: Color,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Black,
            color = color,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MutedBrown,
        )
    }
}

@Composable
private fun SessionStatusCard(
    sessionState: SessionUiState,
    onRetry: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "游客账号状态",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = EspressoText,
            )
            when (sessionState) {
                SessionUiState.Loading -> {
                    Text(
                        text = "正在连接服务端初始化匿名身份...",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                    )
                }

                is SessionUiState.Remote -> {
                    Text(
                        text = "已连接云端 · 游客 ID: ${sessionState.session.userId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = VerdictGreen,
                    )
                }

                is SessionUiState.Cached -> {
                    Text(
                        text = "离线缓存模式 · 游客 ID: ${sessionState.session.userId}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                    )
                    Text(
                        text = sessionState.reason,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBrown,
                    )
                }

                is SessionUiState.Failure -> {
                    Text(
                        text = sessionState.reason,
                        style = MaterialTheme.typography.bodySmall,
                        color = VerdictRed,
                    )
                    Button(
                        onClick = onRetry,
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        Text("重新连接")
                    }
                }
            }
        }
    }
}
