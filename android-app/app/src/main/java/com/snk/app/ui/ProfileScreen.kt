package com.snk.app.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.snk.app.SnkApplication
import com.snk.app.data.auth.AnonymousSession
import com.snk.app.data.auth.AnonymousSessionResult
import com.snk.app.data.auth.RecoveryCodeResult
import com.snk.app.data.draft.DraftSyncStatus
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.data.record.VERDICT_WISHLIST
import com.snk.app.data.record.exportSnacksAsMarkdown
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictPurple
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
    onAccountRecovered: (AnonymousSession) -> Unit = {},
) {
    val context = LocalContext.current
    val application = context.applicationContext as SnkApplication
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

    var recoveryCode by remember(sessionUserId) { mutableStateOf<String?>(null) }
    var recoveryMessage by remember { mutableStateOf<String?>(null) }
    var isFetchingCode by remember { mutableStateOf(false) }
    var showRecoverDialog by remember { mutableStateOf(false) }
    var recoverCodeInput by remember { mutableStateOf("") }
    var recoverDialogError by remember { mutableStateOf<String?>(null) }
    var isRecovering by remember { mutableStateOf(false) }

    val totalRecords = remember(snackGroups) { snackGroups.sumOf { it.purchaseCount } }
    val repurchaseCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_REPURCHASE } }
    val avoidCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_AVOID } }
    val wishlistCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_WISHLIST } }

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
                        StatMetricBox(label = "零食数", value = "${snackGroups.size}", color = EspressoText)
                        StatMetricBox(label = "累计记录", value = "$totalRecords", color = Terracotta)
                        StatMetricBox(label = "会回购", value = "$repurchaseCount", color = VerdictGreen)
                        StatMetricBox(label = "已避雷", value = "$avoidCount", color = VerdictRed)
                        StatMetricBox(label = "想买", value = "$wishlistCount", color = VerdictPurple)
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

        // Feature #7: Account Recovery Code & Local Export Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(
                        text = "换机迁移与数据备份",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EspressoText,
                    )
                    Text(
                        text = "记下 8 位迁移码，换新手机时输入即可完整找回你的全部零食记录；也可随时导出文字清单。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                    )
                    if (!recoveryCode.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = SoftBeige,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = recoveryCode.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = FontFamily.Monospace,
                                    fontWeight = FontWeight.Black,
                                    color = EspressoText,
                                )
                                TextButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("SNK迁移码", recoveryCode))
                                        recoveryMessage = "迁移码已复制到剪贴板。"
                                    },
                                ) {
                                    Text("复制", color = Terracotta, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                    recoveryMessage?.let {
                        Text(text = it, style = MaterialTheme.typography.labelSmall, color = VerdictGreen)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = {
                                val uid = sessionUserId ?: return@OutlinedButton
                                coroutineScope.launch {
                                    isFetchingCode = true
                                    recoveryMessage = null
                                    when (val res = application.container.anonymousSessionRepository.getOrCreateRecoveryCode(uid)) {
                                        is RecoveryCodeResult.Success -> {
                                            recoveryCode = res.code
                                            recoveryMessage = "请妥善保存此迁移码。"
                                        }

                                        is RecoveryCodeResult.Failure -> {
                                            recoveryMessage = res.message
                                        }
                                    }
                                    isFetchingCode = false
                                }
                            },
                            enabled = !isFetchingCode && sessionUserId != null,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(if (isFetchingCode) "获取中..." else "查看迁移码", style = MaterialTheme.typography.labelMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                recoverCodeInput = ""
                                recoverDialogError = null
                                showRecoverDialog = true
                            },
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("输入码恢复", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                    Button(
                        onClick = {
                            val markdown = exportSnacksAsMarkdown(snackGroups)
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "SNK 零食本清单备份")
                                putExtra(Intent.EXTRA_TEXT, markdown)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "导出零食清单"))
                        },
                        enabled = snackGroups.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("导出零食清单 (Markdown)", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Offline Drafts Queue Section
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

    if (showRecoverDialog) {
        AlertDialog(
            onDismissRequest = { if (!isRecovering) showRecoverDialog = false },
            title = { Text("输入迁移码恢复数据") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = recoverCodeInput,
                        onValueChange = { recoverCodeInput = it; recoverDialogError = null },
                        label = { Text("8 位迁移码（如：A7K9-M2P4）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    recoverDialogError?.let {
                        Text(text = it, style = MaterialTheme.typography.bodySmall, color = VerdictRed)
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !isRecovering && recoverCodeInput.trim().length >= 8,
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                    onClick = {
                        coroutineScope.launch {
                            isRecovering = true
                            recoverDialogError = null
                            when (
                                val res = application.container.anonymousSessionRepository
                                    .recoverAccountByCode(recoverCodeInput.trim())
                            ) {
                                is AnonymousSessionResult.Remote -> {
                                    showRecoverDialog = false
                                    recoveryCode = null
                                    recoveryMessage = "已恢复账号 #${res.session.userId}，正在同步历史记录..."
                                    onAccountRecovered(res.session)
                                }

                                is AnonymousSessionResult.Cached -> {
                                    showRecoverDialog = false
                                    onAccountRecovered(res.session)
                                }

                                is AnonymousSessionResult.Failure -> {
                                    recoverDialogError = res.reason
                                }
                            }
                            isRecovering = false
                        }
                    },
                ) {
                    Text(if (isRecovering) "恢复中..." else "确认恢复")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRecoverDialog = false }, enabled = !isRecovering) {
                    Text("取消")
                }
            },
        )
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
