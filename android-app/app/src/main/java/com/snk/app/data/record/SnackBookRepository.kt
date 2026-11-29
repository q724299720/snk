package com.snk.app.data.record

import android.content.Context
import android.net.Uri
import com.snk.app.data.draft.DraftRecordRepository
import com.snk.app.data.draft.FoodRecordDraftCreateRequest
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.food.FoodSearchRepository
import com.snk.app.data.food.ManualFoodCreateResult
import com.snk.app.data.local.CachedFoodRecordDao
import com.snk.app.data.local.CachedFoodRecordEntity
import com.snk.app.sync.DraftSyncTrigger
import com.snk.app.util.ImageCompressor
import com.snk.app.util.PinyinSearchHelper
import java.io.File
import java.time.OffsetDateTime
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext

enum class SnackSortOption(val label: String) {
    RECENT("最近"),
    HIGHEST_RATING("高分"),
    MOST_BOUGHT("常买"),
}

data class SnackGroupSummary(
    val foodItemId: Long,
    val foodName: String,
    val foodBrand: String?,
    val foodCategory: String,
    val foodSubcategory: String?,
    val foodItemType: String,
    val foodBarcode: String?,
    val displayImageUrl: String?,
    val purchaseCount: Int,
    val averageRating: Double,
    val latestVerdict: String,
    val latestComment: String?,
    val latestRecordTime: String,
    val commonPrice: Double?,
    val minPrice: Double?,
    val minPriceLocation: String?,
    val avgPrice: Double?,
    val priceCount: Int,
    val topTags: List<String>,
    val records: List<FoodRecordHistoryItem>,
    val searchBlob: String,
    val pinyinBlob: String,
) {
    val isWishlistOnly: Boolean
        get() = records.all { it.verdict == VERDICT_WISHLIST }

    fun toFoodSearchItem(): FoodSearchItem = FoodSearchItem(
        id = foodItemId,
        name = foodName,
        itemType = foodItemType,
        category = foodCategory,
        subcategory = foodSubcategory,
        brand = foodBrand,
        barcode = foodBarcode,
        coverImageUrl = displayImageUrl,
        averageRating = averageRating,
        auditStatus = "approved",
    )
}

sealed interface QuickSaveOutcome {
    data class Synced(val item: FoodRecordHistoryItem) : QuickSaveOutcome
    data class SavedToDraft(val draftId: Long, val message: String) : QuickSaveOutcome
    data class Failure(val message: String) : QuickSaveOutcome
}

class SnackBookRepository(
    private val context: Context,
    private val cachedRecordDao: CachedFoodRecordDao,
    private val recordRepository: FoodRecordRepository,
    private val foodSearchRepository: FoodSearchRepository,
    private val draftRecordRepository: DraftRecordRepository,
    private val draftSyncTrigger: DraftSyncTrigger,
) {
    private val prefs = context.getSharedPreferences("snk_sync_cursor", Context.MODE_PRIVATE)

    fun observeMyRecords(userId: Long): Flow<List<FoodRecordHistoryItem>> =
        cachedRecordDao.observeByUser(userId).map { list -> list.map(CachedFoodRecordEntity::toModel) }

    fun observeSnackGroups(userId: Long): Flow<List<SnackGroupSummary>> =
        observeMyRecords(userId).map(::groupRecordsBySnack)

    suspend fun syncNow(userId: Long, forceFull: Boolean = false): FoodRecordSyncResult {
        if (userId <= 0L) {
            return FoodRecordSyncResult.Failure("游客身份尚未初始化。")
        }
        val cursorKey = "since_$userId"
        val since = if (forceFull) null else prefs.getString(cursorKey, null)
        val result = recordRepository.syncRecords(userId = userId, since = since, limit = 200)
        if (result is FoodRecordSyncResult.Success) {
            val entities = result.records.map(FoodRecordHistoryItem::toCachedEntity)
            if (result.isFullSnapshot) {
                cachedRecordDao.replaceAllForUser(userId, entities)
            } else {
                if (entities.isNotEmpty()) {
                    cachedRecordDao.upsertAll(entities)
                }
                if (result.deletedIds.isNotEmpty()) {
                    cachedRecordDao.deleteByIds(result.deletedIds)
                }
            }
            if (!result.serverTime.isNullOrBlank()) {
                prefs.edit().putString(cursorKey, result.serverTime).apply()
            }
        }
        return result
    }

    /**
     * Zero-wait save: copies & compresses local photos to app private storage, writes an optimistic
     * record immediately to Room (so Home renders it in <50ms with local photos), and schedules
     * WorkManager to upload images & sync to server silently in the background!
     */
    suspend fun queueZeroWaitSave(
        userId: Long,
        existingFood: FoodSearchItem?,
        foodName: String,
        foodBrand: String,
        foodItemType: String = "packaged_product",
        foodCategory: String = "snack",
        foodSubcategory: String = "",
        foodBarcode: String = "",
        rating: Int,
        verdict: String,
        quickTags: List<String>,
        comment: String,
        price: Double?,
        location: String,
        isPublic: Boolean,
        localPhotoUris: List<Uri>,
        alreadyUploadedImages: List<FoodRecordImageAttachment> = emptyList(),
    ): QuickSaveOutcome {
        val normalizedName = (existingFood?.name ?: foodName).trim()
        if (normalizedName.isBlank()) {
            return QuickSaveOutcome.Failure("请先输入零食名称。")
        }

        // Fast-path: if no pending local photos to upload, try instant network save first
        if (localPhotoUris.isEmpty()) {
            val direct = quickSaveRecord(
                userId = userId,
                existingFood = existingFood,
                foodName = normalizedName,
                foodBrand = foodBrand,
                foodItemType = foodItemType,
                foodCategory = foodCategory,
                foodSubcategory = foodSubcategory,
                foodBarcode = foodBarcode,
                rating = rating,
                verdict = verdict,
                quickTags = quickTags,
                comment = comment,
                price = price,
                location = location,
                isPublic = isPublic,
                images = alreadyUploadedImages,
            )
            if (direct is QuickSaveOutcome.Synced || direct is QuickSaveOutcome.SavedToDraft) {
                return direct
            }
            // If offline while creating a brand-new snack, fall through to offline draft queueing!
        }

        // Copy & compress selected photos into app-private draft-media/ directory (~50ms)
        val stagedPaths = withContext(Dispatchers.IO) {
            val mediaDir = File(context.filesDir, "draft-media").apply { mkdirs() }
            localPhotoUris.mapNotNull { uri ->
                runCatching {
                    val compressed = ImageCompressor.compress(context, uri)
                    val target = File(mediaDir, "draft-${UUID.randomUUID()}.jpg")
                    target.writeBytes(compressed.bytes)
                    target.absolutePath
                }.getOrNull()
            }
        }

        val isNewFood = existingFood == null
        val draft = draftRecordRepository.createDraft(
            FoodRecordDraftCreateRequest(
                userId = userId,
                foodItemId = existingFood?.id ?: 0L,
                foodName = normalizedName,
                category = existingFood?.category ?: foodCategory,
                subcategory = foodSubcategory.trim().ifBlank { existingFood?.subcategory },
                brand = foodBrand.trim().ifBlank { existingFood?.brand },
                barcode = foodBarcode.trim().ifBlank { existingFood?.barcode },
                rating = rating,
                comment = comment.trim(),
                sourceType = if (isNewFood) "manual" else "text_search",
                isPublic = isPublic,
                verdict = verdict,
                quickTags = quickTags,
                price = price,
                location = location.trim().ifBlank { null },
                localImagePaths = stagedPaths,
                isNewFood = isNewFood,
            ),
        )

        // Optimistically insert into local Room cache with negative ID (-draft.id) for 0ms display!
        val nowIso = OffsetDateTime.now().toString()
        val optimisticAttachments = stagedPaths.map { path ->
            val fileUri = Uri.fromFile(File(path)).toString()
            FoodRecordImageAttachment(imageUrl = fileUri, thumbnailUrl = fileUri)
        } + alreadyUploadedImages
        val optimisticFoodId = existingFood?.id ?: (-draft.id)
        val optimisticRecord = FoodRecordHistoryItem(
            id = -draft.id,
            userId = userId,
            foodItemId = optimisticFoodId,
            foodName = normalizedName,
            foodItemType = existingFood?.itemType ?: foodItemType,
            foodCategory = existingFood?.category ?: foodCategory,
            foodSubcategory = foodSubcategory.trim().ifBlank { existingFood?.subcategory },
            foodBrand = foodBrand.trim().ifBlank { existingFood?.brand },
            foodCoverImageUrl = existingFood?.coverImageUrl ?: optimisticAttachments.firstOrNull()?.thumbnailUrl,
            sourceType = if (isNewFood) "manual" else "text_search",
            isPublic = isPublic,
            rating = rating,
            comment = comment.trim().ifBlank { null },
            likeCount = 0,
            recordTime = nowIso,
            createdAt = nowIso,
            images = optimisticAttachments,
            verdict = verdict,
            quickTags = quickTags,
            price = price,
            location = location.trim().ifBlank { null },
            updatedAt = nowIso,
            foodBarcode = foodBarcode.trim().ifBlank { existingFood?.barcode },
        )
        cachedRecordDao.upsert(optimisticRecord.toCachedEntity())

        // Trigger WorkManager to upload images & sync to cloud in the background
        draftSyncTrigger.scheduleDraftSync(draft.id)

        return QuickSaveOutcome.SavedToDraft(
            draftId = draft.id,
            message = "已本地保存，正在后台静默同步与上传图片。",
        )
    }

    suspend fun syncDraftToRemote(
        draftId: Long,
        userId: Long,
        existingFood: FoodSearchItem?,
        foodName: String,
        foodBrand: String,
        foodCategory: String,
        foodSubcategory: String,
        foodBarcode: String,
        rating: Int,
        verdict: String,
        quickTags: List<String>,
        comment: String,
        price: Double?,
        location: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
    ): QuickSaveOutcome {
        val outcome = quickSaveRecord(
            userId = userId,
            existingFood = existingFood,
            foodName = foodName,
            foodBrand = foodBrand,
            foodCategory = foodCategory,
            foodSubcategory = foodSubcategory,
            foodBarcode = foodBarcode,
            rating = rating,
            verdict = verdict,
            quickTags = quickTags,
            comment = comment,
            price = price,
            location = location,
            isPublic = isPublic,
            images = images,
            createDraftOnNetworkFailure = false,
        )
        if (outcome is QuickSaveOutcome.Synced) {
            // Remove optimistic temporary record (-draftId) now that real synced record is cached!
            cachedRecordDao.deleteById(-draftId)
        }
        return outcome
    }

    suspend fun quickSaveRecord(
        userId: Long,
        existingFood: FoodSearchItem?,
        foodName: String,
        foodBrand: String,
        foodItemType: String = "packaged_product",
        foodCategory: String = "snack",
        foodSubcategory: String = "",
        foodBarcode: String = "",
        rating: Int,
        verdict: String,
        quickTags: List<String>,
        comment: String,
        price: Double?,
        location: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
        createDraftOnNetworkFailure: Boolean = true,
    ): QuickSaveOutcome {
        val normalizedName = (existingFood?.name ?: foodName).trim()
        if (normalizedName.isBlank()) {
            return QuickSaveOutcome.Failure("请先输入零食名称。")
        }

        val quickRequest = QuickCreateFoodRecordRequest(
            userId = userId,
            foodItemId = existingFood?.id,
            foodName = if (existingFood == null) normalizedName else null,
            foodBrand = foodBrand.trim().ifBlank { existingFood?.brand },
            foodItemType = existingFood?.itemType ?: foodItemType,
            foodCategory = existingFood?.category ?: foodCategory,
            foodSubcategory = foodSubcategory.trim().ifBlank { existingFood?.subcategory },
            foodBarcode = foodBarcode.trim().ifBlank { existingFood?.barcode },
            sourceType = if (existingFood != null) "text_search" else "manual",
            isPublic = isPublic,
            rating = rating,
            verdict = verdict,
            quickTags = quickTags,
            comment = comment.trim().ifBlank { null },
            price = price,
            location = location.trim().ifBlank { null },
            images = images.map { FoodRecordImageRequest(it.imageUrl, it.thumbnailUrl) },
        )

        return when (val quickResult = recordRepository.quickCreateRecord(quickRequest)) {
            is QuickRecordCreateResult.Success -> {
                cachedRecordDao.upsert(quickResult.item.toCachedEntity())
                QuickSaveOutcome.Synced(quickResult.item)
            }

            QuickRecordCreateResult.EndpointNotSupported -> {
                fallbackLegacyCreate(
                    userId = userId,
                    existingFood = existingFood,
                    foodName = normalizedName,
                    foodBrand = foodBrand,
                    foodItemType = foodItemType,
                    foodCategory = foodCategory,
                    foodSubcategory = foodSubcategory,
                    foodBarcode = foodBarcode,
                    rating = rating,
                    verdict = verdict,
                    quickTags = quickTags,
                    comment = comment,
                    price = price,
                    location = location,
                    isPublic = isPublic,
                    images = images,
                )
            }

            is QuickRecordCreateResult.Failure -> {
                if (quickResult.reason == FoodRecordCreateFailureReason.NETWORK && createDraftOnNetworkFailure) {
                    val isNewFood = existingFood == null
                    val draft = draftRecordRepository.createDraft(
                        FoodRecordDraftCreateRequest(
                            userId = userId,
                            foodItemId = existingFood?.id ?: 0L,
                            foodName = normalizedName,
                            category = existingFood?.category ?: foodCategory,
                            subcategory = foodSubcategory.trim().ifBlank { existingFood?.subcategory },
                            brand = foodBrand.trim().ifBlank { existingFood?.brand },
                            barcode = foodBarcode.trim().ifBlank { existingFood?.barcode },
                            rating = rating,
                            comment = comment.trim(),
                            sourceType = if (isNewFood) "manual" else "text_search",
                            isPublic = isPublic,
                            verdict = verdict,
                            quickTags = quickTags,
                            price = price,
                            location = location.trim().ifBlank { null },
                            isNewFood = isNewFood,
                        ),
                    )
                    draftSyncTrigger.scheduleDraftSync(draft.id)
                    QuickSaveOutcome.SavedToDraft(draft.id, "当前网络不可用，已保存到离线草稿，恢复网络自动补传。")
                } else {
                    QuickSaveOutcome.Failure(quickResult.message)
                }
            }
        }
    }

    private suspend fun fallbackLegacyCreate(
        userId: Long,
        existingFood: FoodSearchItem?,
        foodName: String,
        foodBrand: String,
        foodItemType: String,
        foodCategory: String,
        foodSubcategory: String,
        foodBarcode: String,
        rating: Int,
        verdict: String,
        quickTags: List<String>,
        comment: String,
        price: Double?,
        location: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
    ): QuickSaveOutcome {
        val targetFood = if (existingFood != null) {
            existingFood
        } else {
            val coverThumb = images.firstOrNull()?.thumbnailUrl ?: images.firstOrNull()?.imageUrl
            when (
                val manual = foodSearchRepository.createManualFoodItem(
                    userId = userId,
                    name = foodName,
                    itemType = foodItemType,
                    category = foodCategory,
                    subcategory = foodSubcategory,
                    brand = foodBrand,
                    barcode = foodBarcode,
                    coverImageUrl = coverThumb,
                )
            ) {
                is ManualFoodCreateResult.Success -> manual.item
                is ManualFoodCreateResult.Failure -> return QuickSaveOutcome.Failure(manual.message)
            }
        }

        val sourceType = if (existingFood != null) "text_search" else "manual"
        val mergedComment = buildMergedFallbackComment(comment, quickTags, price, location)
        val safeVerdict = if (verdict == VERDICT_WISHLIST) VERDICT_NEUTRAL else verdict
        return when (
            val created = recordRepository.createRecordWithDetails(
                userId = userId,
                foodItemId = targetFood.id,
                rating = rating,
                comment = mergedComment,
                sourceType = sourceType,
                isPublic = isPublic,
                images = images,
                verdict = safeVerdict,
                quickTags = quickTags,
                price = price,
                location = location,
            )
        ) {
            is FoodRecordCreateResult.Success -> {
                val hydrated = FoodRecordHistoryItem(
                    id = created.recordId,
                    userId = userId,
                    foodItemId = targetFood.id,
                    foodName = targetFood.name,
                    foodItemType = targetFood.itemType,
                    foodCategory = targetFood.category,
                    foodSubcategory = targetFood.subcategory,
                    foodBrand = targetFood.brand,
                    foodCoverImageUrl = targetFood.coverImageUrl ?: images.firstOrNull()?.thumbnailUrl,
                    sourceType = sourceType,
                    isPublic = isPublic,
                    rating = rating,
                    comment = comment.trim().ifBlank { null },
                    likeCount = created.likeCount,
                    recordTime = created.recordTime,
                    createdAt = created.recordTime,
                    images = images,
                    verdict = verdict,
                    quickTags = quickTags,
                    price = price,
                    location = location.trim().ifBlank { null },
                    updatedAt = created.recordTime,
                    foodBarcode = targetFood.barcode,
                )
                cachedRecordDao.upsert(hydrated.toCachedEntity())
                QuickSaveOutcome.Synced(hydrated)
            }

            is FoodRecordCreateResult.Failure -> {
                QuickSaveOutcome.Failure(created.message)
            }
        }
    }

    suspend fun updateRecordAndCache(
        original: FoodRecordHistoryItem,
        rating: Int,
        verdict: String,
        quickTags: List<String>,
        comment: String,
        price: Double?,
        location: String?,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
    ): FoodRecordUpdateResult {
        val result = recordRepository.updateRecord(
            recordId = original.id,
            userId = original.userId,
            rating = rating,
            comment = comment,
            isPublic = isPublic,
            images = images,
            verdict = verdict,
            quickTags = quickTags,
            price = price,
            location = location,
        )
        if (result is FoodRecordUpdateResult.Success) {
            val updated = original.copy(
                rating = result.rating,
                verdict = verdict,
                quickTags = quickTags,
                comment = result.comment,
                price = price,
                location = location?.trim()?.ifBlank { null },
                isPublic = result.isPublic,
                images = images,
                updatedAt = result.updatedAt.ifBlank { original.updatedAt },
            )
            cachedRecordDao.upsert(updated.toCachedEntity())
        }
        return result
    }

    suspend fun deleteRecordAndCache(recordId: Long, userId: Long): FoodRecordDeleteResult {
        if (recordId < 0L) {
            // Deleting an unsynced optimistic local record
            cachedRecordDao.deleteById(recordId)
            draftRecordRepository.deleteDraft(-recordId)
            return FoodRecordDeleteResult.Success
        }
        val result = recordRepository.deleteRecord(recordId = recordId, userId = userId)
        if (result is FoodRecordDeleteResult.Success) {
            cachedRecordDao.deleteById(recordId)
        }
        return result
    }

    suspend fun mergeSnacks(
        userId: Long,
        sourceFoodItemId: Long,
        targetFoodItemId: Long,
    ): FoodMergeResult {
        val result = recordRepository.mergeUserFoodRecords(userId, sourceFoodItemId, targetFoodItemId)
        if (result is FoodMergeResult.Success) {
            syncNow(userId, forceFull = true)
        }
        return result
    }
}

private fun buildMergedFallbackComment(
    comment: String,
    quickTags: List<String>,
    price: Double?,
    location: String,
): String {
    val cleanComment = comment.trim()
    if (cleanComment.isNotBlank()) return cleanComment
    val parts = buildList {
        if (quickTags.isNotEmpty()) add(quickTags.joinToString(" · "))
        if (price != null) add("¥${String.format(Locale.US, "%.1f", price)}")
        if (location.isNotBlank()) add(location.trim())
    }
    return parts.joinToString(" | ")
}

fun groupRecordsBySnack(records: List<FoodRecordHistoryItem>): List<SnackGroupSummary> {
    if (records.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<Long, MutableList<FoodRecordHistoryItem>>()
    records.forEach { record ->
        grouped.getOrPut(record.foodItemId) { mutableListOf() }.add(record)
    }
    return grouped.values.map { list ->
        val latest = list.first()
        val ratedRecords = list.filter { it.verdict != VERDICT_WISHLIST }
        val avgRating = if (ratedRecords.isNotEmpty()) {
            ratedRecords.map { it.rating }.average()
        } else {
            0.0
        }
        val displayImage = list.firstNotNullOfOrNull { it.displayImageUrl }
        val pricedRecords = list.filter { it.price != null }
        val minPriceRecord = pricedRecords.minByOrNull { it.price!! }
        val avgPrice = if (pricedRecords.isNotEmpty()) {
            pricedRecords.map { it.price!! }.average()
        } else {
            null
        }
        val commonPrice = pricedRecords.firstOrNull()?.price
        val tags = list.flatMap { it.quickTags }.distinct().take(4)
        val rawSearchText = buildString {
            append(latest.foodName).append(' ')
            latest.foodBrand?.let { append(it).append(' ') }
            append(latest.foodCategory).append(' ')
            latest.foodSubcategory?.let { append(it).append(' ') }
            latest.foodBarcode?.let { append(it).append(' ') }
            list.forEach { r ->
                r.comment?.let { append(it).append(' ') }
                r.quickTags.forEach { append(it).append(' ') }
                r.location?.let { append(it).append(' ') }
            }
        }
        val searchBlob = rawSearchText.lowercase(Locale.ROOT)
        val pinyinBlob = buildString {
            append(PinyinSearchHelper.toInitials(rawSearchText))
            append(' ')
            append(PinyinSearchHelper.toCompactInitials(latest.foodName))
            latest.foodBrand?.let {
                append(' ')
                append(PinyinSearchHelper.toCompactInitials(it))
            }
        }.lowercase(Locale.ROOT)

        SnackGroupSummary(
            foodItemId = latest.foodItemId,
            foodName = latest.foodName,
            foodBrand = latest.foodBrand,
            foodCategory = latest.foodCategory,
            foodSubcategory = latest.foodSubcategory,
            foodItemType = latest.foodItemType,
            foodBarcode = list.firstNotNullOfOrNull { it.foodBarcode?.takeIf(String::isNotBlank) },
            displayImageUrl = displayImage,
            purchaseCount = list.size,
            averageRating = avgRating,
            latestVerdict = latest.verdict,
            latestComment = list.firstNotNullOfOrNull { it.comment?.takeIf(String::isNotBlank) },
            latestRecordTime = latest.recordTime,
            commonPrice = commonPrice,
            minPrice = minPriceRecord?.price,
            minPriceLocation = minPriceRecord?.location,
            avgPrice = avgPrice,
            priceCount = pricedRecords.size,
            topTags = tags,
            records = list,
            searchBlob = searchBlob,
            pinyinBlob = pinyinBlob,
        )
    }
}

fun filterSnackGroups(
    groups: List<SnackGroupSummary>,
    query: String,
    verdictFilter: String? = null,
    categoryFilter: String? = null,
    sortOption: SnackSortOption = SnackSortOption.RECENT,
): List<SnackGroupSummary> {
    val filtered = groups.filter { group ->
        val matchesVerdict = when (verdictFilter) {
            null -> true
            VERDICT_WISHLIST -> group.latestVerdict == VERDICT_WISHLIST
            else -> group.latestVerdict == verdictFilter
        }
        val matchesCategory = categoryFilter == null || group.foodCategory == categoryFilter
        val matchesQuery = PinyinSearchHelper.matchesQuery(group.searchBlob, group.pinyinBlob, query)
        matchesVerdict && matchesCategory && matchesQuery
    }
    return when (sortOption) {
        SnackSortOption.RECENT -> filtered
        SnackSortOption.HIGHEST_RATING -> filtered.sortedWith(
            compareByDescending<SnackGroupSummary> { !it.isWishlistOnly }
                .thenByDescending { it.averageRating }
                .thenByDescending { it.purchaseCount },
        )
        SnackSortOption.MOST_BOUGHT -> filtered.sortedWith(
            compareByDescending<SnackGroupSummary> { it.purchaseCount }
                .thenByDescending { it.averageRating },
        )
    }
}

fun findSimilarBoughtSnacks(
    groups: List<SnackGroupSummary>,
    rawInputName: String,
): List<SnackGroupSummary> {
    val normalized = rawInputName.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
    if (normalized.length < 2) return emptyList()
    return groups.filter { group ->
        val groupName = group.foodName.trim().lowercase(Locale.ROOT).replace(Regex("\\s+"), "")
        groupName == normalized || groupName.contains(normalized) || normalized.contains(groupName)
    }.take(3)
}

fun findLocalSnackByBarcode(
    groups: List<SnackGroupSummary>,
    rawBarcode: String,
): SnackGroupSummary? {
    val code = rawBarcode.trim()
    if (code.isBlank()) return null
    return groups.firstOrNull { it.foodBarcode == code }
}

fun exportSnacksAsMarkdown(groups: List<SnackGroupSummary>): String = buildString {
    append("# 我的 SNK 零食本清单\n\n")
    append("共记录 ${groups.size} 款零食，累计 ${groups.sumOf { it.purchaseCount }} 次。\n\n")
    groups.forEach { g ->
        val verdictLabel = when (g.latestVerdict) {
            VERDICT_REPURCHASE -> "会回购"
            VERDICT_AVOID -> "避雷"
            VERDICT_WISHLIST -> "想买"
            else -> "一般"
        }
        val ratingStr = if (g.isWishlistOnly) "待尝" else "★${String.format(Locale.US, "%.1f", g.averageRating)}"
        append("## ${g.foodName} [$verdictLabel · $ratingStr · ${g.purchaseCount}次]\n")
        g.minPrice?.let {
            append("- 最低价：¥${String.format(Locale.US, "%.1f", it)}")
            g.minPriceLocation?.let { loc -> append("（$loc）") }
            append('\n')
        }
        if (g.topTags.isNotEmpty()) {
            append("- 标签：${g.topTags.joinToString(" · ")}\n")
        }
        g.records.forEach { r ->
            append("- ${r.recordTime.take(10)}")
            if (r.verdict != VERDICT_WISHLIST) append(" · ${r.rating}分")
            r.price?.let { append(" · ¥${String.format(Locale.US, "%.1f", it)}") }
            r.location?.let { append(" · $it") }
            r.comment?.takeIf(String::isNotBlank)?.let { append("：$it") }
            append('\n')
        }
        append('\n')
    }
}

private fun serializeImages(images: List<FoodRecordImageAttachment>): String =
    images.joinToString("\n") { "${it.imageUrl}\t${it.thumbnailUrl.orEmpty()}" }

private fun deserializeImages(
    serialized: String,
    fallbackImage: String?,
    fallbackThumb: String?,
): List<FoodRecordImageAttachment> {
    if (serialized.isNotBlank()) {
        val parsed = serialized.lineSequence()
            .filter(String::isNotBlank)
            .mapNotNull { line ->
                val parts = line.split("\t")
                val url = parts.getOrNull(0)?.trim().orEmpty()
                if (url.isBlank()) null
                else FoodRecordImageAttachment(
                    imageUrl = url,
                    thumbnailUrl = parts.getOrNull(1)?.trim()?.ifBlank { null },
                )
            }
            .toList()
        if (parsed.isNotEmpty()) return parsed
    }
    return fallbackImage?.takeIf(String::isNotBlank)?.let {
        listOf(FoodRecordImageAttachment(imageUrl = it, thumbnailUrl = fallbackThumb))
    }.orEmpty()
}

private fun FoodRecordHistoryItem.toCachedEntity(): CachedFoodRecordEntity {
    val rawSearch = buildString {
        append(foodName).append(' ')
        foodBrand?.let { append(it).append(' ') }
        append(foodCategory).append(' ')
        foodSubcategory?.let { append(it).append(' ') }
        foodBarcode?.let { append(it).append(' ') }
        comment?.let { append(it).append(' ') }
        quickTags.forEach { append(it).append(' ') }
        location?.let { append(it).append(' ') }
    }
    return CachedFoodRecordEntity(
        id = id,
        userId = userId,
        foodItemId = foodItemId,
        foodName = foodName,
        foodItemType = foodItemType,
        foodCategory = foodCategory,
        foodSubcategory = foodSubcategory,
        foodBrand = foodBrand,
        foodBarcode = foodBarcode,
        foodCoverImageUrl = foodCoverImageUrl,
        sourceType = sourceType,
        isPublic = isPublic,
        rating = rating,
        verdict = verdict,
        quickTagsRaw = quickTags.joinToString(","),
        comment = comment,
        price = price,
        location = location,
        likeCount = likeCount,
        recordTime = recordTime,
        createdAt = createdAt,
        updatedAt = updatedAt,
        primaryImageUrl = images.firstOrNull()?.imageUrl,
        primaryThumbnailUrl = images.firstOrNull()?.thumbnailUrl,
        imagesSerialized = serializeImages(images),
        searchBlob = rawSearch.lowercase(Locale.ROOT),
        pinyinBlob = (PinyinSearchHelper.toInitials(rawSearch) + " " + PinyinSearchHelper.toCompactInitials(foodName)).lowercase(Locale.ROOT),
    )
}

private fun CachedFoodRecordEntity.toModel(): FoodRecordHistoryItem = FoodRecordHistoryItem(
    id = id,
    userId = userId,
    foodItemId = foodItemId,
    foodName = foodName,
    foodItemType = foodItemType,
    foodCategory = foodCategory,
    foodSubcategory = foodSubcategory,
    foodBrand = foodBrand,
    foodCoverImageUrl = foodCoverImageUrl,
    sourceType = sourceType,
    isPublic = isPublic,
    rating = rating,
    comment = comment,
    likeCount = likeCount,
    recordTime = recordTime,
    createdAt = createdAt,
    images = deserializeImages(imagesSerialized, primaryImageUrl, primaryThumbnailUrl),
    verdict = verdict,
    quickTags = quickTagsRaw.split(",").map(String::trim).filter(String::isNotBlank),
    price = price,
    location = location,
    updatedAt = updatedAt,
    foodBarcode = foodBarcode,
)
