package com.snk.app.ui

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.snk.app.SnkApplication
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.record.QuickSaveOutcome
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_NEUTRAL
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.data.record.VERDICT_WISHLIST
import com.snk.app.data.record.findSimilarBoughtSnacks
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.LightMutedBrown
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.StarGold
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictAmber
import com.snk.app.ui.theme.VerdictAmberBg
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictGreenBg
import com.snk.app.ui.theme.VerdictPurple
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.WarmCream
import java.io.File
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private const val MAX_QUICK_RECORD_PHOTOS = 3

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickRecordScreen(
    existingFood: FoodSearchItem?,
    initialName: String,
    initialBarcode: String = "",
    initialPhotoUri: Uri?,
    sessionState: SessionUiState,
    onClose: () -> Unit,
    onSaved: (Long?) -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext as SnkApplication
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    val sessionUserId = sessionState.userIdOrNull()

    // Observe local snack groups for 0ms duplicate detection (Feature #1)
    val localGroups by remember(sessionUserId) {
        if (sessionUserId == null) flowOf(emptyList())
        else application.container.snackBookRepository.observeSnackGroups(sessionUserId)
    }.collectAsState(initial = emptyList())

    var attachedFood by remember(existingFood?.id) { mutableStateOf(existingFood) }
    var foodName by remember(existingFood?.id, initialName) {
        mutableStateOf(existingFood?.name ?: initialName)
    }
    var foodBrand by remember(existingFood?.id) {
        mutableStateOf(existingFood?.brand.orEmpty())
    }
    var foodBarcode by remember(existingFood?.id, initialBarcode) {
        mutableStateOf(existingFood?.barcode ?: initialBarcode)
    }
    var itemType by remember(existingFood?.id) {
        mutableStateOf(existingFood?.itemType ?: "packaged_product")
    }
    var category by remember(existingFood?.id) {
        mutableStateOf(existingFood?.category ?: "snack")
    }
    var verdict by remember { mutableStateOf(VERDICT_REPURCHASE) }
    var rating by remember { mutableIntStateOf(5) }
    var selectedTags by remember { mutableStateOf<Set<String>>(emptySet()) }
    var comment by remember { mutableStateOf("") }
    var priceText by remember { mutableStateOf("") }
    var location by remember { mutableStateOf("") }
    var isPublic by remember { mutableStateOf(false) }
    var moreExpanded by remember { mutableStateOf(false) }

    // Multi-photo local list (up to 3 photos, zero-wait background silent upload!)
    var selectedPhotoUris by remember(initialPhotoUri) {
        mutableStateOf(listOfNotNull(initialPhotoUri))
    }
    var photoHintMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }
    var previewPhotoIndex by remember { mutableStateOf<Int?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val commentValidation = validateRecordCommentForUi(comment)
    val similarMatches = remember(attachedFood, foodName, localGroups) {
        if (attachedFood != null) emptyList()
        else findSimilarBoughtSnacks(localGroups, foodName)
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null && selectedPhotoUris.size < MAX_QUICK_RECORD_PHOTOS) {
            selectedPhotoUris = selectedPhotoUris + uri
            photoHintMessage = "已本地保存 · 点保存后后台自动上传"
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && selectedPhotoUris.size < MAX_QUICK_RECORD_PHOTOS) {
            selectedPhotoUris = selectedPhotoUris + uri
            photoHintMessage = "已本地保存 · 点保存后后台自动上传"
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempQuickCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            photoHintMessage = "需要相机权限才能拍照。"
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .imePadding()
            .navigationBarsPadding(),
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onClose, enabled = !isSaving) {
                Icon(Icons.Outlined.Close, contentDescription = "关闭", tint = EspressoText)
            }
            Text(
                text = "极速记一笔",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = EspressoText,
                modifier = Modifier.weight(1f),
            )
            if (foodBarcode.isNotBlank()) {
                Surface(shape = RoundedCornerShape(10.dp), color = SoftBeige) {
                    Text(
                        text = "条码 ${foodBarcode.takeLast(6)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MutedBrown,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Snack Name & Brand Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val lockedFood = attachedFood
                    if (lockedFood != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = lockedFood.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = EspressoText,
                                modifier = Modifier.weight(1f),
                            )
                            if (existingFood == null) {
                                TextButton(onClick = { attachedFood = null }) {
                                    Text("改建新条目", style = MaterialTheme.typography.labelSmall, color = MutedBrown)
                                }
                            } else {
                                Surface(shape = RoundedCornerShape(10.dp), color = SoftBeige) {
                                    Text(
                                        text = categoryDisplayLabel(lockedFood.category),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }
                        if (!lockedFood.brand.isNullOrBlank()) {
                            Text(
                                text = "品牌：${lockedFood.brand}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedBrown,
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = foodName,
                                onValueChange = { foodName = it },
                                modifier = Modifier.weight(1f),
                                placeholder = { Text("零食名称（如：乐事青柠味）", maxLines = 1) },
                                singleLine = true,
                                enabled = !isSaving,
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Terracotta,
                                    unfocusedBorderColor = Color(0xFFE9DED2),
                                ),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Surface(shape = RoundedCornerShape(10.dp), color = Color(0xFFFDECE2)) {
                                Text(
                                    text = "新建零食",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Terracotta,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }

                        // 0ms Duplicate Snack Warning Banner (Feature #1)
                        if (similarMatches.isNotEmpty()) {
                            val topMatch = similarMatches.first()
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = VerdictAmberBg,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        attachedFood = topMatch.toFoodSearchItem()
                                        foodName = topMatch.foodName
                                        foodBrand = topMatch.foodBrand.orEmpty()
                                    },
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = "你已记录过「${topMatch.foodName}」（${verdictDisplayLabel(topMatch.latestVerdict)} · ★${String.format(Locale.US, "%.1f", topMatch.averageRating)}）",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = VerdictAmber,
                                    )
                                    Text(
                                        text = "点此直接追加到同一档案，避免重复建卡片 →",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedBrown,
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = foodBrand,
                            onValueChange = { foodBrand = it },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("品牌（选填，如：乐事、奥利奥）") },
                            singleLine = true,
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = Terracotta,
                                unfocusedBorderColor = Color(0xFFE9DED2),
                            ),
                        )
                    }
                }
            }

            // Core Verdict Selector (includes Wishlist!)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "下次还买吗？",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    VerdictChoiceButton(
                        label = "会回购",
                        selected = verdict == VERDICT_REPURCHASE,
                        activeColor = VerdictGreen,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            verdict = VERDICT_REPURCHASE
                            if (rating < 4) rating = 5
                        },
                    )
                    VerdictChoiceButton(
                        label = "一般",
                        selected = verdict == VERDICT_NEUTRAL,
                        activeColor = VerdictAmber,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            verdict = VERDICT_NEUTRAL
                            rating = 3
                        },
                    )
                    VerdictChoiceButton(
                        label = "避雷",
                        selected = verdict == VERDICT_AVOID,
                        activeColor = VerdictRed,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            verdict = VERDICT_AVOID
                            if (rating > 2) rating = 2
                        },
                    )
                    VerdictChoiceButton(
                        label = "想买",
                        selected = verdict == VERDICT_WISHLIST,
                        activeColor = VerdictPurple,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            verdict = VERDICT_WISHLIST
                            rating = 3
                        },
                    )
                }

                // Interactive 5-star row (hidden when Wishlist is selected!)
                AnimatedVisibility(visible = verdict != VERDICT_WISHLIST) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        (1..5).forEach { value ->
                            IconButton(
                                onClick = {
                                    rating = value
                                    verdict = when {
                                        value >= 4 -> VERDICT_REPURCHASE
                                        value <= 2 -> VERDICT_AVOID
                                        else -> VERDICT_NEUTRAL
                                    }
                                },
                                modifier = Modifier.size(36.dp),
                                enabled = !isSaving,
                            ) {
                                Icon(
                                    imageVector = if (value <= rating) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                                    contentDescription = "$value 分",
                                    tint = if (value <= rating) StarGold else LightMutedBrown,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "$rating 分",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = EspressoText,
                        )
                    }
                }
            }

            // Quick Review Tags
            if (verdict != VERDICT_WISHLIST) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "快捷标签（点一下就行）",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = EspressoText,
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        DEFAULT_QUICK_TAGS.forEach { tag ->
                            val isSelected = selectedTags.contains(tag)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (isSelected) Color(0xFFFDECE2) else SoftBeige,
                                border = if (isSelected) BorderStroke(1.dp, Terracotta) else null,
                                modifier = Modifier.clickable(enabled = !isSaving) {
                                    selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                                },
                            ) {
                                Text(
                                    text = tag,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                                    color = if (isSelected) Terracotta else EspressoText,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                        }
                    }
                }
            }

            // One-line / multi-line review input
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = {
                    Text(
                        if (verdict == VERDICT_WISHLIST) {
                            "写一句种草备注（如：小红书刷到的，去山姆买）"
                        } else {
                            "写一句评价（选填），如：冰镇后超脆、5.9元闭眼冲"
                        },
                    )
                },
                minLines = 2,
                maxLines = 4,
                isError = commentValidation.hasError,
                supportingText = {
                    Text(commentValidation.message ?: "${comment.trim().length}/$MAX_RECORD_COMMENT_LENGTH")
                },
                enabled = !isSaving,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = CardWhite,
                    unfocusedContainerColor = CardWhite,
                    focusedBorderColor = Terracotta,
                    unfocusedBorderColor = Color(0xFFE9DED2),
                ),
            )

            // Multi-Photo Strip (up to 3 photos, zero-wait background silent upload!)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "包装 / 配料表实拍 (${selectedPhotoUris.size}/$MAX_QUICK_RECORD_PHOTOS)",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = EspressoText,
                                maxLines = 1,
                            )
                            Text(
                                text = photoHintMessage ?: "支持拍包装正面+配料表，点保存秒存并后台上传",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selectedPhotoUris.isNotEmpty()) VerdictGreen else MutedBrown,
                            )
                        }
                        if (selectedPhotoUris.size < MAX_QUICK_RECORD_PHOTOS) {
                            Row {
                                IconButton(
                                    enabled = !isSaving,
                                    onClick = {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context,
                                            Manifest.permission.CAMERA,
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            val uri = createTempQuickCameraUri(context)
                                            pendingCameraUri = uri
                                            cameraLauncher.launch(uri)
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                ) {
                                    Icon(Icons.Outlined.CameraAlt, contentDescription = "拍照", tint = EspressoText)
                                }
                                IconButton(
                                    enabled = !isSaving,
                                    onClick = {
                                        galleryLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                        )
                                    },
                                ) {
                                    Icon(Icons.Outlined.PhotoLibrary, contentDescription = "相册", tint = EspressoText)
                                }
                            }
                        }
                    }

                    if (selectedPhotoUris.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            selectedPhotoUris.forEachIndexed { idx, uri ->
                                Box(modifier = Modifier.size(68.dp)) {
                                    AsyncImage(
                                        model = uri,
                                        contentDescription = "配图 ${idx + 1}",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { previewPhotoIndex = idx },
                                    )
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(2.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color.Black.copy(alpha = 0.65f))
                                            .clickable {
                                                selectedPhotoUris = selectedPhotoUris.toMutableList().also { it.removeAt(idx) }
                                            },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "删除图片",
                                            tint = Color.White,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Collapsible "More Info" Accordion (Category / Price / Channel / Public / Barcode)
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { moreExpanded = !moreExpanded }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "更多信息（分类 · 价格 · 渠道 · 公开）",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MutedBrown,
                        )
                        Icon(
                            imageVector = if (moreExpanded) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MutedBrown,
                        )
                    }
                    AnimatedVisibility(visible = moreExpanded) {
                        Column(
                            modifier = Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            if (attachedFood == null) {
                                Text("分类", style = MaterialTheme.typography.labelLarge, color = EspressoText)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    SNACK_CATEGORY_OPTIONS.forEach { opt ->
                                        FilterChip(
                                            selected = category == opt.value,
                                            onClick = {
                                                category = opt.value
                                                itemType = when (opt.value) {
                                                    "fruit" -> "fruit"
                                                    "meal" -> "dish"
                                                    else -> "packaged_product"
                                                }
                                            },
                                            label = { Text(opt.label) },
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = priceText,
                                    onValueChange = { priceText = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("价格（元）") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    shape = RoundedCornerShape(14.dp),
                                )
                                OutlinedTextField(
                                    value = location,
                                    onValueChange = { location = it },
                                    modifier = Modifier.weight(1f),
                                    label = { Text("渠道/店名") },
                                    placeholder = { Text("盒马/山姆/淘宝") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(14.dp),
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("公开到「发现」分享区", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text("默认仅自己可见，开启后大家可参考", style = MaterialTheme.typography.labelSmall, color = MutedBrown)
                                }
                                Switch(
                                    checked = isPublic,
                                    onCheckedChange = { isPublic = it },
                                    enabled = !isSaving,
                                )
                            }
                        }
                    }
                }
            }

            errorMessage?.let { msg ->
                Text(text = msg, style = MaterialTheme.typography.bodySmall, color = VerdictRed)
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Bottom Sticky Save CTA (ZERO-WAIT: NEVER blocked by image upload!)
        Surface(
            color = WarmCream,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = {
                    val userId = sessionUserId
                    if (userId == null) {
                        errorMessage = "游客身份尚未初始化，请稍候重试。"
                        return@Button
                    }
                    val parsedPrice = priceText.trim().takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    if (priceText.isNotBlank() && (parsedPrice == null || parsedPrice < 0.0)) {
                        errorMessage = "请输入合法的非负价格数字。"
                        return@Button
                    }
                    coroutineScope.launch {
                        isSaving = true
                        errorMessage = null
                        when (
                            val outcome = application.container.snackBookRepository.queueZeroWaitSave(
                                userId = userId,
                                existingFood = attachedFood,
                                foodName = foodName,
                                foodBrand = foodBrand,
                                foodItemType = itemType,
                                foodCategory = category,
                                foodBarcode = foodBarcode,
                                rating = if (verdict == VERDICT_WISHLIST) 3 else rating,
                                verdict = verdict,
                                quickTags = if (verdict == VERDICT_WISHLIST) emptyList() else selectedTags.toList(),
                                comment = comment,
                                price = parsedPrice,
                                location = location,
                                isPublic = isPublic,
                                localPhotoUris = selectedPhotoUris,
                            )
                        ) {
                            is QuickSaveOutcome.Synced -> onSaved(outcome.item.foodItemId)
                            is QuickSaveOutcome.SavedToDraft -> onSaved(null)
                            is QuickSaveOutcome.Failure -> errorMessage = outcome.message
                        }
                        isSaving = false
                    }
                },
                enabled = !isSaving && !commentValidation.hasError && foodName.isNotBlank(),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = if (isSaving) "保存中..." else if (verdict == VERDICT_WISHLIST) "加入想买清单" else "保存记录",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }

    previewPhotoIndex?.let { idx ->
        FullScreenImageViewerDialog(
            imageUrls = selectedPhotoUris.map(Uri::toString),
            initialIndex = idx,
            onDismiss = { previewPhotoIndex = null },
        )
    }
}

@Composable
private fun VerdictChoiceButton(
    label: String,
    selected: Boolean,
    activeColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (selected) activeColor else SoftBeige,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 11.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(modifier = Modifier.width(3.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else EspressoText,
                maxLines = 1,
            )
        }
    }
}

private fun createTempQuickCameraUri(context: Context): Uri {
    val imageDirectory = File(context.cacheDir, "record-camera").apply { mkdirs() }
    val imageFile = File(imageDirectory, "camera-${UUID.randomUUID()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}
