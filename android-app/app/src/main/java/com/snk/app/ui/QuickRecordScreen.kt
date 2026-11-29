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
import androidx.compose.runtime.LaunchedEffect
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
import com.snk.app.data.record.FoodRecordImageAttachment
import com.snk.app.data.record.QuickSaveOutcome
import com.snk.app.data.record.RecordImageUploadResult
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_NEUTRAL
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.LightMutedBrown
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.StarGold
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictAmber
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictGreenBg
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.WarmCream
import com.snk.app.util.ImageCompressor
import java.io.File
import java.util.UUID
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuickRecordScreen(
    existingFood: FoodSearchItem?,
    initialName: String,
    initialPhotoUri: Uri?,
    sessionState: SessionUiState,
    onClose: () -> Unit,
    onSaved: (Long?) -> Unit,
) {
    val context = LocalContext.current
    val application = context.applicationContext as SnkApplication
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()

    var foodName by remember(existingFood?.id, initialName) {
        mutableStateOf(existingFood?.name ?: initialName)
    }
    var foodBrand by remember(existingFood?.id) {
        mutableStateOf(existingFood?.brand.orEmpty())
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

    var selectedPhotoUri by remember(initialPhotoUri) { mutableStateOf(initialPhotoUri) }
    var uploadedImage by remember { mutableStateOf<FoodRecordImageAttachment?>(null) }
    var isUploadingImage by remember { mutableStateOf(false) }
    var photoStatusMessage by remember { mutableStateOf<String?>(null) }
    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val commentValidation = validateRecordCommentForUi(comment)

    suspend fun compressAndUpload(uri: Uri) {
        isUploadingImage = true
        photoStatusMessage = "图片上传中..."
        try {
            val compressed = ImageCompressor.compress(context, uri)
            when (
                val res = application.container.foodRecordRepository.uploadRecordImage(
                    imageBytes = compressed.bytes,
                    fileName = compressed.fileName,
                    contentType = compressed.contentType,
                )
            ) {
                is RecordImageUploadResult.Success -> {
                    uploadedImage = res.image
                    photoStatusMessage = "图片已就绪"
                }

                is RecordImageUploadResult.Failure -> {
                    photoStatusMessage = res.message
                }
            }
        } catch (_: Exception) {
            photoStatusMessage = "图片读取失败，请重选"
        } finally {
            isUploadingImage = false
        }
    }

    // Automatically pre-upload OCR photo if passed in!
    LaunchedEffect(initialPhotoUri) {
        if (initialPhotoUri != null && uploadedImage == null) {
            compressAndUpload(initialPhotoUri)
        }
    }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val uri = pendingCameraUri
        if (success && uri != null) {
            selectedPhotoUri = uri
            uploadedImage = null
            coroutineScope.launch { compressAndUpload(uri) }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri
            uploadedImage = null
            coroutineScope.launch { compressAndUpload(uri) }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) {
            val uri = createTempQuickCameraUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            photoStatusMessage = "需要相机权限才能拍照。"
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (existingFood != null) {
                            Text(
                                text = existingFood.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = EspressoText,
                                modifier = Modifier.weight(1f),
                            )
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SoftBeige,
                            ) {
                                Text(
                                    text = categoryDisplayLabel(existingFood.category),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedBrown,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        } else {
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
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFFFDECE2),
                            ) {
                                Text(
                                    text = "新建零食",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Terracotta,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                    if (existingFood == null) {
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
                    } else if (!existingFood.brand.isNullOrBlank()) {
                        Text(
                            text = "品牌：${existingFood.brand}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MutedBrown,
                        )
                    }
                }
            }

            // Core Verdict Selector ("下次还买吗？")
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "下次还买吗？",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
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
                }
                // Interactive 5-star row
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

            // Quick Review Tags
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

            // One-line / multi-line review input
            OutlinedTextField(
                value = comment,
                onValueChange = { comment = it },
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("写一句评价（选填），如：冰镇后超脆、5.9元闭眼冲") },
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

            // Compact Photo Strip
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = CardWhite),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (selectedPhotoUri != null) {
                        AsyncImage(
                            model = selectedPhotoUri,
                            contentDescription = "已选配图",
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Crop,
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(54.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(SoftBeige),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = null,
                                tint = MutedBrown,
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (selectedPhotoUri != null) "实拍配图" else "包装实拍（选填）",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = EspressoText,
                            maxLines = 1,
                        )
                        photoStatusMessage?.let { status ->
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (uploadedImage != null) VerdictGreenBg else SoftBeige,
                                modifier = Modifier.padding(top = 3.dp),
                            ) {
                                Text(
                                    text = status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (uploadedImage != null) VerdictGreen else MutedBrown,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                        }
                    }
                    IconButton(
                        enabled = !isSaving && !isUploadingImage,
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
                        enabled = !isSaving && !isUploadingImage,
                        onClick = {
                            galleryLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                    ) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = "相册", tint = EspressoText)
                    }
                    if (selectedPhotoUri != null) {
                        IconButton(
                            enabled = !isSaving && !isUploadingImage,
                            onClick = {
                                selectedPhotoUri = null
                                uploadedImage = null
                                photoStatusMessage = null
                            },
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "移除图片", tint = MutedBrown)
                        }
                    }
                }
            }

            // Collapsible "More Info" Accordion (Category / Price / Channel / Public)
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
                            if (existingFood == null) {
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
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = VerdictRed,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))
        }

        // Bottom Sticky Save CTA
        Surface(
            color = WarmCream,
            shadowElevation = 4.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Button(
                onClick = {
                    val userId = sessionState.userIdOrNull()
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
                            val outcome = application.container.snackBookRepository.quickSaveRecord(
                                userId = userId,
                                existingFood = existingFood,
                                foodName = foodName,
                                foodBrand = foodBrand,
                                foodItemType = itemType,
                                foodCategory = category,
                                rating = rating,
                                verdict = verdict,
                                quickTags = selectedTags.toList(),
                                comment = comment,
                                price = parsedPrice,
                                location = location,
                                isPublic = isPublic,
                                images = uploadedImage?.let { listOf(it) }.orEmpty(),
                            )
                        ) {
                            is QuickSaveOutcome.Synced -> {
                                onSaved(outcome.item.foodItemId)
                            }

                            is QuickSaveOutcome.SavedToDraft -> {
                                onSaved(null)
                            }

                            is QuickSaveOutcome.Failure -> {
                                errorMessage = outcome.message
                            }
                        }
                        isSaving = false
                    }
                },
                enabled = !isSaving && !isUploadingImage && !commentValidation.hasError && foodName.isNotBlank(),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                contentPadding = PaddingValues(vertical = 14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text(
                    text = when {
                        isSaving -> "保存中..."
                        isUploadingImage -> "图片上传中..."
                        else -> "保存记录"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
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
        shape = RoundedCornerShape(20.dp),
        color = if (selected) activeColor else SoftBeige,
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(vertical = 12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (selected) Color.White else EspressoText,
            )
        }
    }
}

private fun createTempQuickCameraUri(context: Context): Uri {
    val imageDirectory = File(context.cacheDir, "record-camera").apply { mkdirs() }
    val imageFile = File(imageDirectory, "camera-${UUID.randomUUID()}.jpg")
    return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", imageFile)
}
