package com.snk.app.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import coil.compose.AsyncImage
import com.snk.app.SnkApplication
import com.snk.app.data.record.FoodRecordHistoryItem
import com.snk.app.data.record.FoodRecordImageAttachment
import com.snk.app.data.record.FoodRecordUpdateResult
import com.snk.app.data.record.RecordImageUploadResult
import com.snk.app.data.record.VERDICT_AVOID
import com.snk.app.data.record.VERDICT_NEUTRAL
import com.snk.app.data.record.VERDICT_REPURCHASE
import com.snk.app.data.record.VERDICT_WISHLIST
import com.snk.app.ui.theme.CardWhite
import com.snk.app.ui.theme.EspressoText
import com.snk.app.ui.theme.MutedBrown
import com.snk.app.ui.theme.SoftBeige
import com.snk.app.ui.theme.Terracotta
import com.snk.app.ui.theme.VerdictAmber
import com.snk.app.ui.theme.VerdictGreen
import com.snk.app.ui.theme.VerdictPurple
import com.snk.app.ui.theme.VerdictRed
import com.snk.app.ui.theme.WarmCream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RecordEditScreen(
    record: FoodRecordHistoryItem,
    onBack: () -> Unit,
    onUpdated: (FoodRecordHistoryItem) -> Unit,
) {
    val application = LocalContext.current.applicationContext as SnkApplication
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var rating by remember(record.id) { mutableIntStateOf(record.rating) }
    var verdict by remember(record.id) { mutableStateOf(record.verdict) }
    var selectedTags by remember(record.id) { mutableStateOf(record.quickTags.toSet()) }
    var comment by remember(record.id) { mutableStateOf(record.comment.orEmpty()) }
    var priceText by remember(record.id) { mutableStateOf(record.price?.toString().orEmpty()) }
    var location by remember(record.id) { mutableStateOf(record.location.orEmpty()) }
    var isPublic by remember(record.id) { mutableStateOf(record.isPublic) }
    var isSaving by remember(record.id) { mutableStateOf(false) }
    var updateResult by remember(record.id) { mutableStateOf<FoodRecordUpdateResult?>(null) }
    var currentImages by remember(record.id) { mutableStateOf(record.images) }
    var selectedImageUri by remember(record.id) { mutableStateOf<Uri?>(null) }
    var imageUploadMessage by remember(record.id) { mutableStateOf<String?>(null) }
    var isUploadingImage by remember(record.id) { mutableStateOf(false) }
    val commentValidation = validateRecordCommentForUi(comment)
    val feedback = buildRecordEditFeedback(updateResult)
    val imageSaveValidation = validateRecordImageForSave(
        hasSelectedImage = selectedImageUri != null,
        hasUploadedImage = selectedImageUri == null || currentImages.isNotEmpty(),
        isUploadingImage = isUploadingImage,
    )
    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) {
            return@rememberLauncherForActivityResult
        }
        selectedImageUri = uri
        currentImages = emptyList()
        imageUploadMessage = "图片上传中..."
        updateResult = null
        coroutineScope.launch {
            isUploadingImage = true
            imageUploadMessage = try {
                val payload = readEditableRecordImagePayload(context, uri)
                when (
                    val result = application.container.foodRecordRepository.uploadRecordImage(
                        imageBytes = payload.bytes,
                        fileName = payload.fileName,
                        contentType = payload.contentType,
                    )
                ) {
                    is RecordImageUploadResult.Success -> {
                        currentImages = listOf(result.image)
                        "图片已上传，保存修改后会替换原图片。"
                    }

                    is RecordImageUploadResult.Failure -> result.message
                }
            } catch (_: Exception) {
                "图片读取失败，请重新选择。"
            }
            isUploadingImage = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .verticalScroll(scrollState)
            .imePadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = "编辑记录",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = EspressoText,
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = record.foodName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = EspressoText,
                )
                Text(
                    text = formatRecordEditMeta(record),
                    style = MaterialTheme.typography.bodySmall,
                    color = MutedBrown,
                )
            }
        }

        // Verdict selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            listOf(
                Triple(VERDICT_REPURCHASE, "会回购", VerdictGreen),
                Triple(VERDICT_NEUTRAL, "一般", VerdictAmber),
                Triple(VERDICT_AVOID, "避雷", VerdictRed),
                Triple(VERDICT_WISHLIST, "想买", VerdictPurple),
            ).forEach { (value, label, color) ->
                val selected = verdict == value
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (selected) color else SoftBeige,
                    modifier = Modifier
                        .weight(1f)
                        .clickable(enabled = !isSaving) {
                            verdict = value
                            rating = when (value) {
                                VERDICT_REPURCHASE -> if (rating < 4) 5 else rating
                                VERDICT_AVOID -> if (rating > 2) 2 else rating
                                else -> 3
                            }
                            updateResult = null
                        },
                ) {
                    Box(
                        modifier = Modifier.padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Color.White else EspressoText,
                        )
                    }
                }
            }
        }

        // Star rating selector
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            (1..5).forEach { value ->
                Button(
                    onClick = {
                        rating = value
                        verdict = when {
                            value >= 4 -> VERDICT_REPURCHASE
                            value <= 2 -> VERDICT_AVOID
                            else -> VERDICT_NEUTRAL
                        }
                        updateResult = null
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (rating == value) Terracotta else SoftBeige,
                        contentColor = if (rating == value) Color.White else EspressoText,
                    ),
                    enabled = !isSaving,
                ) {
                    Text(if (rating == value) "$value 分" else value.toString())
                }
            }
        }

        // Quick tags
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            DEFAULT_QUICK_TAGS.forEach { tag ->
                val isSelected = selectedTags.contains(tag)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) Color(0xFFFDECE2) else SoftBeige,
                    border = if (isSelected) BorderStroke(1.dp, Terracotta) else null,
                    modifier = Modifier.clickable(enabled = !isSaving) {
                        selectedTags = if (isSelected) selectedTags - tag else selectedTags + tag
                        updateResult = null
                    },
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) Terracotta else EspressoText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }

        OutlinedTextField(
            value = comment,
            onValueChange = {
                comment = it
                updateResult = null
            },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("备注（可选）") },
            supportingText = {
                Text(commentValidation.message ?: "${comment.trim().length}/$MAX_RECORD_COMMENT_LENGTH")
            },
            isError = commentValidation.hasError,
            minLines = 2,
            maxLines = 5,
            shape = RoundedCornerShape(16.dp),
            enabled = !isSaving,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it; updateResult = null },
                modifier = Modifier.weight(1f),
                label = { Text("价格（元）") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = RoundedCornerShape(14.dp),
                enabled = !isSaving,
            )
            OutlinedTextField(
                value = location,
                onValueChange = { location = it; updateResult = null },
                modifier = Modifier.weight(1f),
                label = { Text("购买渠道") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                enabled = !isSaving,
            )
        }

        EditableRecordImagesCard(
            selectedImageUri = selectedImageUri,
            currentImages = currentImages,
            imageUploadMessage = imageUploadMessage,
            isUploadingImage = isUploadingImage,
            onPickImage = {
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onRemoveImage = {
                selectedImageUri = null
                currentImages = emptyList()
                imageUploadMessage = "图片已移除，保存修改后记录将不再显示图片。"
                updateResult = null
            },
        )
        imageSaveValidation.message?.let { message ->
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = VerdictRed)
        }

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = CardWhite),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "公开到「发现」分享区", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Bold)
                    Text(text = "关闭时仅自己可见", style = MaterialTheme.typography.labelSmall, color = MutedBrown)
                }
                Switch(
                    checked = isPublic,
                    onCheckedChange = {
                        isPublic = it
                        updateResult = null
                    },
                    enabled = !isSaving,
                )
            }
        }

        feedback?.let { message ->
            Text(
                text = message,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (updateResult is FoodRecordUpdateResult.Failure) VerdictRed else VerdictGreen,
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedButton(
                onClick = onBack,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(16.dp),
                enabled = !isSaving,
            ) {
                Text("返回")
            }
            Button(
                onClick = {
                    val parsedPrice = priceText.trim().takeIf { it.isNotBlank() }?.toDoubleOrNull()
                    coroutineScope.launch {
                        isSaving = true
                        val result = application.container.snackBookRepository.updateRecordAndCache(
                            original = record,
                            rating = rating,
                            verdict = verdict,
                            quickTags = selectedTags.toList(),
                            comment = comment,
                            price = parsedPrice,
                            location = location,
                            isPublic = isPublic,
                            images = currentImages,
                        )
                        updateResult = result
                        if (result is FoodRecordUpdateResult.Success) {
                            onUpdated(
                                record.copy(
                                    rating = result.rating,
                                    verdict = verdict,
                                    quickTags = selectedTags.toList(),
                                    comment = result.comment,
                                    price = parsedPrice,
                                    location = location.trim().ifBlank { null },
                                    isPublic = result.isPublic,
                                    images = currentImages,
                                ),
                            )
                            onBack()
                        }
                        isSaving = false
                    }
                },
                modifier = Modifier.weight(1.3f),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = Terracotta),
                enabled = !isSaving && !isUploadingImage && imageSaveValidation.canSave && !commentValidation.hasError,
            ) {
                Text(if (isSaving) "保存中..." else "保存修改")
            }
        }
    }
}

@Composable
private fun EditableRecordImagesCard(
    selectedImageUri: Uri?,
    currentImages: List<FoodRecordImageAttachment>,
    imageUploadMessage: String?,
    isUploadingImage: Boolean,
    onPickImage: () -> Unit,
    onRemoveImage: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = CardWhite),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(text = "记录图片", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            selectedImageUri?.let { uri ->
                AsyncImage(
                    model = uri,
                    contentDescription = "Selected replacement record image",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(14.dp)),
                    contentScale = ContentScale.Crop,
                )
            } ?: if (currentImages.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(SoftBeige),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(text = "暂无图片", style = MaterialTheme.typography.bodySmall, color = MutedBrown)
                }
            } else {
                currentImages.forEachIndexed { index, image ->
                    AsyncImage(
                        model = image.thumbnailUrl ?: image.imageUrl,
                        contentDescription = "Record image ${index + 1}",
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(160.dp)
                            .clip(RoundedCornerShape(14.dp)),
                        contentScale = ContentScale.Crop,
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onPickImage,
                    shape = RoundedCornerShape(14.dp),
                    enabled = !isUploadingImage,
                ) {
                    Text(if (isUploadingImage) "上传中..." else "选择新图片")
                }
                if (currentImages.isNotEmpty() || selectedImageUri != null) {
                    OutlinedButton(
                        onClick = onRemoveImage,
                        shape = RoundedCornerShape(14.dp),
                        enabled = !isUploadingImage,
                    ) {
                        Text("移除图片")
                    }
                }
            }
            imageUploadMessage?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (currentImages.isNotEmpty()) VerdictGreen else MutedBrown,
                )
            }
        }
    }
}

internal fun buildRecordEditFeedback(result: FoodRecordUpdateResult?): String? = when (result) {
    null -> null
    is FoodRecordUpdateResult.Success -> "记录已更新。"
    is FoodRecordUpdateResult.Failure -> result.message
}

private fun formatRecordEditMeta(record: FoodRecordHistoryItem): String = buildString {
    append(categoryDisplayLabel(record.foodCategory))
    record.foodSubcategory?.takeIf { it.isNotBlank() }?.let {
        append(" / ")
        append(it)
    }
    record.foodBrand?.takeIf { it.isNotBlank() }?.let {
        append(" / ")
        append(it)
    }
}

private data class EditableRecordImagePayload(
    val bytes: ByteArray,
    val fileName: String,
    val contentType: String,
)

private fun readEditableRecordImagePayload(context: Context, imageUri: Uri): EditableRecordImagePayload {
    val bitmap = decodeEditableRecordBitmap(context, imageUri)
    val maxDim = 1280
    val scaled = if (bitmap.width <= maxDim && bitmap.height <= maxDim) {
        bitmap
    } else {
        val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
        Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    }
    val bytes = ByteArrayOutputStream().use { output ->
        scaled.compress(Bitmap.CompressFormat.JPEG, 78, output)
        output.toByteArray()
    }
    return EditableRecordImagePayload(
        bytes = bytes,
        fileName = "record-edit-${System.currentTimeMillis()}.jpg",
        contentType = "image/jpeg",
    )
}

private fun decodeEditableRecordBitmap(context: Context, imageUri: Uri): Bitmap {
    val resolver = context.contentResolver
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(resolver, imageUri)) { decoder, _, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } else {
        @Suppress("DEPRECATION")
        MediaStore.Images.Media.getBitmap(resolver, imageUri)
    }
}
