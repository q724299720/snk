package com.snk.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.SwapVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import com.snk.app.SnkApplication
import com.snk.app.data.draft.DraftSyncStatus
import com.snk.app.data.food.BarcodeLookupResult
import com.snk.app.data.food.FoodOcrSearchResult
import com.snk.app.data.food.FoodReportResult
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.food.FoodSearchResult
import com.snk.app.data.food.OcrSearchQueryBuilder
import com.snk.app.data.record.SnackGroupSummary
import com.snk.app.data.record.SnackSortOption
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_NEUTRAL
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.data.record.VERDICT_WISHLIST
import com.snk.app.data.record.filterSnackGroups
import com.snk.app.data.record.findLocalSnackByBarcode
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.LightMutedBrown
import com.snk.app.ui.theme.LocalSearchTint
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.StarGold
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictAmber
import com.snk.app.ui.theme.VerdictAmberBg
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictGreenBg
import com.snk.app.ui.theme.VerdictPurple
import com.snk.app.ui.theme.VerdictPurpleBg
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.VerdictRedBg
import com.snk.app.ui.theme.WarmCream
import java.io.File
import java.io.IOException
import java.util.Locale
import java.util.UUID
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SnackBookScreen(
    sessionState: SessionUiState,
    isSyncing: Boolean,
    pendingScannedBarcode: String? = null,
    onScannedBarcodeConsumed: () -> Unit = {},
    onOpenBarcodeScanner: () -> Unit = {},
    onRequestSync: () -> Unit,
    onOpenSnackDetail: (Long) -> Unit,
    onQuickRecordExisting: (FoodSearchItem, Uri?) -> Unit,
    onQuickRecordNew: (String, String, Uri?) -> Unit,
    onOpenProfileDrafts: () -> Unit,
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
    val pendingDraftCount = remember(drafts) {
        drafts.count { it.syncStatus != DraftSyncStatus.SYNCED }
    }

    var query by remember { mutableStateOf("") }
    var selectedVerdictFilter by remember { mutableStateOf<String?>(null) }
    var selectedCategoryFilter by remember { mutableStateOf<String?>(null) }
    var sortOption by remember { mutableStateOf(SnackSortOption.RECENT) }
    var recentQueries by remember { mutableStateOf<List<String>>(emptyList()) }

    var remoteSearchState by remember { mutableStateOf<FoodSearchResult?>(null) }
    var isRemoteSearching by remember { mutableStateOf(false) }
    var skipNextRemoteQuery by remember { mutableStateOf<String?>(null) }

    var ocrSuggestedQueries by remember { mutableStateOf<List<String>>(emptyList()) }
    var isOcrProcessing by remember { mutableStateOf(false) }
    var ocrStatusMessage by remember { mutableStateOf<String?>(null) }
    var lastOcrPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var reportTargetItem by remember { mutableStateOf<FoodSearchItem?>(null) }
    var reportReasonInput by remember { mutableStateOf("") }
    var reportFeedback by remember { mutableStateOf<String?>(null) }
    var barcodeHitGroup by remember { mutableStateOf<SnackGroupSummary?>(null) }
    var viewerImages by remember { mutableStateOf<List<String>>(emptyList()) }

    LaunchedEffect(Unit) {
        recentQueries = application.container.recentSearchStore.getRecentQueries()
    }

    // Handle barcode returned from BarcodeScannerScreen (0ms local hit -> online catalog -> quick bind new!)
    LaunchedEffect(pendingScannedBarcode, snackGroups) {
        val code = pendingScannedBarcode?.trim().orEmpty()
        if (code.isBlank()) return@LaunchedEffect
        onScannedBarcodeConsumed()
        val localHit = findLocalSnackByBarcode(snackGroups, code)
        if (localHit != null) {
            barcodeHitGroup = localHit
            return@LaunchedEffect
        }
        ocrStatusMessage = "正在查询条码 $code..."
        when (val remote = application.container.foodSearchRepository.lookupByBarcode(code, sessionUserId)) {
            is BarcodeLookupResult.Found -> {
                ocrStatusMessage = null
                onQuickRecordExisting(remote.item, null)
            }

            BarcodeLookupResult.NotFound, is BarcodeLookupResult.Failure -> {
                ocrStatusMessage = "条码 $code 暂无记录，已为你绑定条码，填个名称即可保存。"
                onQuickRecordNew("", code, null)
            }
        }
    }

    // 0ms instant local filter + Pinyin match + Sort over cached Room snack groups
    val filteredLocalGroups = remember(snackGroups, query, selectedVerdictFilter, selectedCategoryFilter, sortOption) {
        filterSnackGroups(
            groups = snackGroups,
            query = query,
            verdictFilter = if (query.isBlank()) selectedVerdictFilter else null,
            categoryFilter = if (query.isBlank()) selectedCategoryFilter else null,
            sortOption = sortOption,
        )
    }

    val totalCount = snackGroups.size
    val repurchaseCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_REPURCHASE } }
    val avoidCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_AVOID } }
    val wishlistCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_WISHLIST } }
    val neutralCount = remember(snackGroups) { snackGroups.count { it.latestVerdict == VERDICT_NEUTRAL } }

    // Async remote catalog search (non-blocking, local results already visible at 0ms)
    LaunchedEffect(query, sessionUserId) {
        val normalized = query.trim()
        if (normalized.isBlank()) {
            isRemoteSearching = false
            remoteSearchState = null
            return@LaunchedEffect
        }
        if (skipNextRemoteQuery == normalized) {
            skipNextRemoteQuery = null
            return@LaunchedEffect
        }
        delay(200)
        isRemoteSearching = true
        val result = application.container.foodSearchRepository.search(normalized, sessionUserId)
        remoteSearchState = result
        isRemoteSearching = false
        if (result is FoodSearchResult.Success) {
            recentQueries = application.container.recentSearchStore.rememberQuery(normalized)
        }
    }

    suspend fun runOcrLookup(uri: Uri) {
        isOcrProcessing = true
        lastOcrPhotoUri = uri
        ocrStatusMessage = "正在识别包装文字..."
        try {
            val rawText = recognizeImageText(context, uri).trim()
            if (rawText.isBlank()) {
                ocrStatusMessage = "未识别到文字，可直接输入搜索或点底部「新建并记录」。"
                return
            }
            val displayQueries = OcrSearchQueryBuilder.buildDisplayQueries(rawText)
            ocrSuggestedQueries = displayQueries
            when (val result = application.container.foodSearchRepository.searchByRecognizedText(rawText, sessionUserId)) {
                is FoodOcrSearchResult.Success -> {
                    val matched = result.matchedQuery.ifBlank { displayQueries.firstOrNull().orEmpty() }
                    skipNextRemoteQuery = matched
                    remoteSearchState = result.result
                    query = matched
                    ocrStatusMessage = "已识别「$matched」（已保留包装图，记一笔可直接复用）"
                }

                is FoodOcrSearchResult.NoMatch -> {
                    val fallback = displayQueries.firstOrNull() ?: result.recognizedText.take(24)
                    query = fallback
                    ocrStatusMessage = "已提取文字「$fallback」，可点下方词组切换或直接新建。"
                }

                is FoodOcrSearchResult.Failure -> {
                    val fallback = displayQueries.firstOrNull().orEmpty()
                    if (fallback.isNotBlank()) {
                        query = fallback
                    }
                    ocrStatusMessage = result.message
                }
            }
        } catch (_: IOException) {
            ocrStatusMessage = "无法读取图片，请重新选择。"
        } catch (_: Exception) {
            ocrStatusMessage = "识别失败，可手动输入名称搜索。"
        } finally {
            isOcrProcessing = false
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            coroutineScope.launch { runOcrLookup(uri) }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            coroutineScope.launch { runOcrLookup(uri) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempOcrCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            ocrStatusMessage = "需要相机权限才能拍包装识别。"
        }
    }

    val localFoodIds = remember(filteredLocalGroups) {
        filteredLocalGroups.mapTo(HashSet()) { it.foodItemId }
    }

    Box(modifier = Modifier.fillMaxSize().background(WarmCream)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header + Sort toggle + Sync icon
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text(
                            text = "我的零食本",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Black,
                            color = EspressoText,
                        )
                        if (isSyncing) {
                            Text(
                                text = "后台同步中...",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedBrown,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // Sort option cycler (Feature #3)
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = SoftBeige,
                            modifier = Modifier.clickable {
                                val values = SnackSortOption.entries
                                sortOption = values[(sortOption.ordinal + 1) % values.size]
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.SwapVert,
                                    contentDescription = "切换排序",
                                    tint = MutedBrown,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = sortOption.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EspressoText,
                                )
                            }
                        }
                        IconButton(onClick = onRequestSync, enabled = !isSyncing) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "同步记录",
                                tint = if (isSyncing) LightMutedBrown else MutedBrown,
                            )
                        }
                    }
                }
            }

            // Search bar with inline Barcode Scan + OCR Camera + Gallery icons
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        if (it.isBlank()) {
                            ocrSuggestedQueries = emptyList()
                            ocrStatusMessage = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = {
                        Text(
                            text = "搜零食 / 品牌 / 拼音首字母...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = LightMutedBrown,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = CardWhite,
                        unfocusedContainerColor = CardWhite,
                        focusedBorderColor = Terracotta,
                        unfocusedBorderColor = Color(0xFFE9DED2),
                    ),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Search,
                            contentDescription = "搜索",
                            tint = MutedBrown,
                        )
                    },
                    trailingIcon = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(end = 4.dp),
                        ) {
                            if (query.isNotEmpty()) {
                                IconButton(
                                    onClick = {
                                        query = ""
                                        ocrSuggestedQueries = emptyList()
                                        ocrStatusMessage = null
                                        lastOcrPhotoUri = null
                                    },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "清空",
                                        tint = MutedBrown,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            } else {
                                IconButton(
                                    onClick = onOpenBarcodeScanner,
                                    modifier = Modifier.size(34.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.QrCodeScanner,
                                        contentDescription = "扫条形码",
                                        tint = EspressoText,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                            }
                            IconButton(
                                enabled = !isOcrProcessing,
                                onClick = {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.CAMERA,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        val uri = createTempOcrCameraUri(context)
                                        pendingCameraUri = uri
                                        cameraLauncher.launch(uri)
                                    } else {
                                        cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                    }
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.CameraAlt,
                                    contentDescription = "拍包装识别",
                                    tint = if (isOcrProcessing) LightMutedBrown else EspressoText,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            IconButton(
                                enabled = !isOcrProcessing,
                                onClick = {
                                    galleryLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                    )
                                },
                                modifier = Modifier.size(34.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PhotoLibrary,
                                    contentDescription = "相册识别",
                                    tint = if (isOcrProcessing) LightMutedBrown else EspressoText,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    },
                )
            }

            // OCR / Barcode status banner
            if (isOcrProcessing || !ocrStatusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SoftBeige,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = ocrStatusMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown,
                            )
                            if (ocrSuggestedQueries.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    ocrSuggestedQueries.take(6).forEach { suggestion ->
                                        AssistChip(
                                            onClick = { query = suggestion },
                                            label = { Text(suggestion, style = MaterialTheme.typography.labelSmall) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // MODE A: HOME VIEW (query is blank)
            if (query.isBlank()) {
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        QuickFilterPill(
                            label = "全部 $totalCount",
                            selected = selectedVerdictFilter == null && selectedCategoryFilter == null,
                            selectedBg = EspressoText,
                            selectedFg = Color.White,
                            unselectedBg = SoftBeige,
                            unselectedFg = EspressoText,
                            onClick = {
                                selectedVerdictFilter = null
                                selectedCategoryFilter = null
                            },
                        )
                        QuickFilterPill(
                            label = "会回购 $repurchaseCount",
                            selected = selectedVerdictFilter == VERDICT_REPURCHASE,
                            selectedBg = VerdictGreen,
                            selectedFg = Color.White,
                            unselectedBg = VerdictGreenBg,
                            unselectedFg = VerdictGreen,
                            onClick = {
                                selectedVerdictFilter = if (selectedVerdictFilter == VERDICT_REPURCHASE) null else VERDICT_REPURCHASE
                            },
                        )
                        QuickFilterPill(
                            label = "避雷 $avoidCount",
                            selected = selectedVerdictFilter == VERDICT_AVOID,
                            selectedBg = VerdictRed,
                            selectedFg = Color.White,
                            unselectedBg = VerdictRedBg,
                            unselectedFg = VerdictRed,
                            onClick = {
                                selectedVerdictFilter = if (selectedVerdictFilter == VERDICT_AVOID) null else VERDICT_AVOID
                            },
                        )
                        QuickFilterPill(
                            label = "想买 $wishlistCount",
                            selected = selectedVerdictFilter == VERDICT_WISHLIST,
                            selectedBg = VerdictPurple,
                            selectedFg = Color.White,
                            unselectedBg = VerdictPurpleBg,
                            unselectedFg = VerdictPurple,
                            onClick = {
                                selectedVerdictFilter = if (selectedVerdictFilter == VERDICT_WISHLIST) null else VERDICT_WISHLIST
                            },
                        )
                        if (neutralCount > 0) {
                            QuickFilterPill(
                                label = "一般 $neutralCount",
                                selected = selectedVerdictFilter == VERDICT_NEUTRAL,
                                selectedBg = VerdictAmber,
                                selectedFg = Color.White,
                                unselectedBg = VerdictAmberBg,
                                unselectedFg = VerdictAmber,
                                onClick = {
                                    selectedVerdictFilter = if (selectedVerdictFilter == VERDICT_NEUTRAL) null else VERDICT_NEUTRAL
                                },
                            )
                        }
                        SNACK_CATEGORY_OPTIONS.forEach { cat ->
                            val count = snackGroups.count { it.foodCategory == cat.value }
                            if (count > 0) {
                                QuickFilterPill(
                                    label = "${cat.label} $count",
                                    selected = selectedCategoryFilter == cat.value,
                                    selectedBg = Terracotta,
                                    selectedFg = Color.White,
                                    unselectedBg = SoftBeige,
                                    unselectedFg = MutedBrown,
                                    onClick = {
                                        selectedCategoryFilter = if (selectedCategoryFilter == cat.value) null else cat.value
                                    },
                                )
                            }
                        }
                    }
                }

                if (pendingDraftCount > 0) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = VerdictAmberBg,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenProfileDrafts),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = "有 $pendingDraftCount 条记录正在后台上传/同步，点击查看",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    color = VerdictAmber,
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                    contentDescription = null,
                                    tint = VerdictAmber,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                if (filteredLocalGroups.isEmpty()) {
                    item {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = CardWhite),
                            elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                        ) {
                            Column(
                                modifier = Modifier.padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Text(
                                    text = if (snackGroups.isEmpty()) "还没有买过的零食记录" else "当前筛选下没有匹配的零食",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = EspressoText,
                                )
                                Text(
                                    text = if (snackGroups.isEmpty()) {
                                        "点右下角「+ 记一笔」或上方扫条码/拍包装，记下你的第一包零食评价，以后复购 1 秒就能查到。"
                                    } else {
                                        "试试切换筛选条件，或者直接在上方搜索框输入关键词/拼音首字母。"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedBrown,
                                )
                                if (snackGroups.isEmpty()) {
                                    Button(
                                        onClick = { onQuickRecordNew("", "", null) },
                                        shape = RoundedCornerShape(14.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                                    ) {
                                        Text("记第一包零食")
                                    }
                                }
                            }
                        }
                    }
                } else {
                    items(filteredLocalGroups, key = { "snack-${it.foodItemId}" }) { group ->
                        HomeSnackGroupCard(
                            group = group,
                            onClick = { onOpenSnackDetail(group.foodItemId) },
                            onClickPhoto = {
                                val urls = group.records.flatMap { r -> r.images.map { it.imageUrl } }
                                    .ifEmpty { listOfNotNull(group.displayImageUrl) }
                                    .distinct()
                                if (urls.isNotEmpty()) {
                                    viewerImages = urls
                                }
                            },
                        )
                    }
                }
            } else {
                // MODE B: INSTANT REPURCHASE SEARCH VIEW (query is non-blank)
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = LocalSearchTint,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Bolt,
                                    contentDescription = null,
                                    tint = StarGold,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "我买过的 · 本地秒出 (${filteredLocalGroups.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EspressoText,
                                )
                            }
                            if (filteredLocalGroups.isEmpty()) {
                                Text(
                                    text = "你还没买过包含「${query.trim()}」的零食，可以看看下方零食库或直接新建记录。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MutedBrown,
                                )
                            } else {
                                filteredLocalGroups.forEach { group ->
                                    BoughtSearchHitCard(
                                        group = group,
                                        onOpenDetail = { onOpenSnackDetail(group.foodItemId) },
                                        onRecordAgain = {
                                            onQuickRecordExisting(group.toFoodSearchItem(), lastOcrPhotoUri)
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = if (isRemoteSearching) "零食库其他口味 · 加载中..." else "零食库其他口味",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MutedBrown,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp),
                    )
                }

                when (val remote = remoteSearchState) {
                    null -> if (!isRemoteSearching) {
                        item {
                            Text(
                                text = "正在匹配零食库...",
                                style = MaterialTheme.typography.bodySmall,
                                color = LightMutedBrown,
                                modifier = Modifier.padding(horizontal = 4.dp),
                            )
                        }
                    }

                    is FoodSearchResult.Failure -> item {
                        Text(
                            text = "离线/弱网中（${remote.message}），上方个人已买记录仍可正常查看。",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown,
                            modifier = Modifier.padding(horizontal = 4.dp),
                        )
                    }

                    is FoodSearchResult.Success -> {
                        val otherItems = remote.items.filterNot { localFoodIds.contains(it.id) }
                        if (otherItems.isEmpty()) {
                            item {
                                Text(
                                    text = "零食库暂无更多未买过的匹配条目。",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LightMutedBrown,
                                    modifier = Modifier.padding(horizontal = 4.dp),
                                )
                            }
                        } else {
                            items(otherItems, key = { "catalog-${it.id}" }) { item ->
                                CatalogCandidateRow(
                                    item = item,
                                    onQuickRecord = { onQuickRecordExisting(item, lastOcrPhotoUri) },
                                    onReport = {
                                        reportTargetItem = item
                                        reportReasonInput = ""
                                        reportFeedback = null
                                    },
                                )
                            }
                        }
                    }
                }

                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = SoftBeige,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onQuickRecordNew(query.trim(), "", lastOcrPhotoUri) },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "没找到这款？直接新建「${query.trim()}」并记录",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = EspressoText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                contentDescription = null,
                                tint = EspressoText,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    }
                }
            }
        }

        // Floating Action Button: + 记一笔
        ExtendedFloatingActionButton(
            onClick = { onQuickRecordNew(query.trim(), "", lastOcrPhotoUri) },
            containerColor = Terracotta,
            contentColor = Color.White,
            shape = RoundedCornerShape(24.dp),
            icon = { Icon(Icons.Outlined.Add, contentDescription = null) },
            text = { Text("记一笔", fontWeight = FontWeight.Bold) },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp),
        )
    }

    // Instant Barcode Local Hit Supermarket Decision Popup (Feature #6)
    barcodeHitGroup?.let { hit ->
        AlertDialog(
            onDismissRequest = { barcodeHitGroup = null },
            title = {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(hit.foodName, modifier = Modifier.weight(1f))
                    VerdictBadge(verdict = hit.latestVerdict)
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (hit.isWishlistOnly) {
                            "这款在你的想买清单里！"
                        } else {
                            "你买过 ${hit.purchaseCount} 次 · 均分 ★${String.format(Locale.US, "%.1f", hit.averageRating)} · 最近 ${formatRelativeSnackTime(hit.latestRecordTime)}"
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = EspressoText,
                    )
                    hit.minPrice?.let {
                        val loc = hit.minPriceLocation?.let { l -> "（$l）" }.orEmpty()
                        Text(
                            text = "历史最低价：¥${String.format(Locale.US, "%.1f", it)}$loc",
                            style = MaterialTheme.typography.bodySmall,
                            color = VerdictGreen,
                        )
                    }
                    hit.latestComment?.let {
                        Text(
                            text = "上次评价：“$it”",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedBrown,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val target = hit
                        barcodeHitGroup = null
                        onOpenSnackDetail(target.foodItemId)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                ) {
                    Text("看档案")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        val target = hit
                        barcodeHitGroup = null
                        onQuickRecordExisting(target.toFoodSearchItem(), null)
                    },
                ) {
                    Text("再记一笔", color = EspressoText)
                }
            },
        )
    }

    // Fullscreen image viewer
    if (viewerImages.isNotEmpty()) {
        FullScreenImageViewerDialog(
            imageUrls = viewerImages,
            initialIndex = 0,
            onDismiss = { viewerImages = emptyList() },
        )
    }

    // On-demand Report Dialog
    reportTargetItem?.let { target ->
        AlertDialog(
            onDismissRequest = { reportTargetItem = null },
            title = { Text("纠错：${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = reportReasonInput,
                        onValueChange = { reportReasonInput = it },
                        label = { Text("请填写纠错原因（如：品牌或分类错误）") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    reportFeedback?.let {
                        Text(text = it, style = MaterialTheme.typography.bodySmall, color = Terracotta)
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val userId = sessionUserId
                        val reason = reportReasonInput.trim()
                        if (userId == null) {
                            reportFeedback = "游客身份尚未初始化。"
                            return@TextButton
                        }
                        if (reason.isBlank()) {
                            reportFeedback = "请先填写具体纠错原因。"
                            return@TextButton
                        }
                        coroutineScope.launch {
                            when (
                                val res = application.container.foodSearchRepository.reportFoodItem(
                                    userId = userId,
                                    foodItemId = target.id,
                                    reason = reason,
                                )
                            ) {
                                is FoodReportResult.Success -> reportTargetItem = null
                                is FoodReportResult.Failure -> reportFeedback = res.message
                            }
                        }
                    },
                ) {
                    Text("提交纠错", color = Terracotta)
                }
            },
            dismissButton = {
                TextButton(onClick = { reportTargetItem = null }) {
                    Text("取消")
                }
            },
        )
    }
}

@Composable
private fun QuickFilterPill(
    label: String,
    selected: Boolean,
    selectedBg: Color,
    selectedFg: Color,
    unselectedBg: Color,
    unselectedFg: Color,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) selectedBg else unselectedBg,
        modifier = Modifier.clickable(onClick = onClick),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) selectedFg else unselectedFg,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun HomeSnackGroupCard(
    group: SnackGroupSummary,
    onClick: () -> Unit,
    onClickPhoto: () -> Unit,
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SnackThumbnail(
                imageUrl = group.displayImageUrl,
                contentDescription = group.foodName,
                size = 76.dp,
                cornerRadius = 14.dp,
                modifier = Modifier.clickable(onClick = onClickPhoto),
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
                        text = group.foodName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = EspressoText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = 6.dp),
                    )
                    VerdictBadge(verdict = group.latestVerdict)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (!group.isWishlistOnly) {
                        Icon(
                            imageVector = Icons.Outlined.Star,
                            contentDescription = null,
                            tint = StarGold,
                            modifier = Modifier.size(16.dp),
                        )
                        Text(
                            text = String.format(Locale.US, "%.1f", group.averageRating),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = EspressoText,
                        )
                    }
                    val metaLine = buildString {
                        if (group.isWishlistOnly) {
                            append("种草待买")
                        } else {
                            append("买过 ${group.purchaseCount} 次")
                        }
                        append(" · ${formatRelativeSnackTime(group.latestRecordTime)}")
                        group.minPrice?.let {
                            append(" · ¥${String.format(Locale.US, "%.1f", it)}")
                        }
                    }
                    Text(
                        text = metaLine,
                        style = MaterialTheme.typography.bodySmall,
                        color = MutedBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                val hasUserNote = !group.latestComment.isNullOrBlank() || group.topTags.isNotEmpty()
                val reviewLine = group.latestComment
                    ?: group.topTags.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                    ?: "点击补充评价备注"
                Text(
                    text = reviewLine,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (hasUserNote) EspressoText else LightMutedBrown,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun BoughtSearchHitCard(
    group: SnackGroupSummary,
    onOpenDetail: () -> Unit,
    onRecordAgain: () -> Unit,
) {
    val accentColor = verdictForegroundColor(group.latestVerdict)
    val quoteBg = if (group.latestVerdict == VERDICT_AVOID) VerdictRedBg else Color(0xFFF9F3EA)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenDetail),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
    ) {
        Row(modifier = Modifier.height(IntrinsicSize.Min)) {
            Box(
                modifier = Modifier
                    .width(5.dp)
                    .fillMaxHeight()
                    .background(accentColor),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SnackThumbnail(
                        imageUrl = group.displayImageUrl,
                        contentDescription = group.foodName,
                        size = 56.dp,
                        cornerRadius = 12.dp,
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Text(
                            text = group.foodName,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EspressoText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            VerdictBadge(verdict = group.latestVerdict)
                            if (!group.isWishlistOnly) {
                                Text(
                                    text = "★ ${String.format(Locale.US, "%.1f", group.averageRating)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = EspressoText,
                                )
                            }
                            Text(
                                text = "买过 ${group.purchaseCount} 次 · ${formatRelativeSnackTime(group.latestRecordTime)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedBrown,
                            )
                        }
                    }
                }
                val quote = group.latestComment
                    ?: group.topTags.takeIf { it.isNotEmpty() }?.joinToString(" · ")
                if (!quote.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(quoteBg)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                    ) {
                        Text(
                            text = "“$quote”",
                            style = MaterialTheme.typography.bodySmall,
                            color = EspressoText,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedButton(
                        onClick = onOpenDetail,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    ) {
                        Text("看详情", style = MaterialTheme.typography.labelMedium, color = EspressoText)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onRecordAgain,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    ) {
                        Text("再记一笔", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }
    }
}

@Composable
private fun CatalogCandidateRow(
    item: FoodSearchItem,
    onQuickRecord: () -> Unit,
    onReport: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.5.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SnackThumbnail(
                imageUrl = item.coverImageUrl,
                contentDescription = item.name,
                size = 48.dp,
                cornerRadius = 10.dp,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                val meta = buildString {
                    item.brand?.takeIf { it.isNotBlank() }?.let { append(it).append(" · ") }
                    append(categoryDisplayLabel(item.category))
                    item.averageRating?.let {
                        append(" · 全站 ${String.format(Locale.US, "%.1f", it)} 分")
                    }
                    if (item.auditStatus != "approved") {
                        append(" · 待审核")
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBrown,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    Text(
                        text = "纠错",
                        style = MaterialTheme.typography.labelSmall,
                        color = LightMutedBrown,
                        modifier = Modifier.clickable(onClick = onReport),
                    )
                }
            }
            OutlinedButton(
                onClick = onQuickRecord,
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
            ) {
                Text("+ 记一笔", style = MaterialTheme.typography.labelMedium, color = EspressoText)
            }
        }
    }
}

private suspend fun recognizeImageText(context: Context, imageUri: Uri): String =
    suspendCancellableCoroutine { continuation ->
        val recognizer = TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
        try {
            val image = InputImage.fromFilePath(context, imageUri)
            recognizer.process(image)
                .addOnSuccessListener { result -> continuation.resume(result.text) }
                .addOnFailureListener { error -> continuation.resumeWithException(error) }
                .addOnCompleteListener { recognizer.close() }
        } catch (exception: Exception) {
            recognizer.close()
            continuation.resumeWithException(exception)
        }
    }

private fun createTempOcrCameraUri(context: Context): Uri {
    val imageDirectory = File(context.cacheDir, "ocr-camera").apply { mkdirs() }
    val imageFile = File(imageDirectory, "camera-${UUID.randomUUID()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}
