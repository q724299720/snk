package com.snk.app.data.record

import android.content.Context
import com.snk.app.data.draft.DraftRecordRepository
import com.snk.app.data.draft.FoodRecordDraftCreateRequest
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.food.FoodSearchRepository
import com.snk.app.data.food.ManualFoodCreateResult
import com.snk.app.data.local.CachedFoodRecordDao
import com.snk.app.data.local.CachedFoodRecordEntity
import com.snk.app.sync.DraftSyncTrigger
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class SnackGroupSummary(
    val foodItemId: Long,
    val foodName: String,
    val foodBrand: String?,
    val foodCategory: String,
    val foodSubcategory: String?,
    val foodItemType: String,
    val displayImageUrl: String?,
    val purchaseCount: Int,
    val averageRating: Double,
    val latestVerdict: String,
    val latestComment: String?,
    val latestRecordTime: String,
    val commonPrice: Double?,
    val topTags: List<String>,
    val records: List<FoodRecordHistoryItem>,
    val searchBlob: String,
) {
    fun toFoodSearchItem(): FoodSearchItem = FoodSearchItem(
        id = foodItemId,
        name = foodName,
        itemType = foodItemType,
        category = foodCategory,
        subcategory = foodSubcategory,
        brand = foodBrand,
        barcode = null,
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
    context: Context,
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

    suspend fun quickSaveRecord(
        userId: Long,
        existingFood: FoodSearchItem?,
        foodName: String,
        foodBrand: String,
        foodItemType: String = "packaged_product",
        foodCategory: String = "snack",
        foodSubcategory: String = "",
        rating: Int,
        verdict: String,
        quickTags: List<String>,
        comment: String,
        price: Double?,
        location: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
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
                if (quickResult.reason == FoodRecordCreateFailureReason.NETWORK && existingFood != null) {
                    val draft = draftRecordRepository.createDraft(
                        FoodRecordDraftCreateRequest(
                            userId = userId,
                            foodItemId = existingFood.id,
                            foodName = existingFood.name,
                            category = existingFood.category,
                            subcategory = existingFood.subcategory,
                            brand = existingFood.brand,
                            barcode = existingFood.barcode,
                            rating = rating,
                            comment = comment.trim(),
                            sourceType = "text_search",
                            isPublic = isPublic,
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
                    barcode = "",
                    coverImageUrl = coverThumb,
                )
            ) {
                is ManualFoodCreateResult.Success -> manual.item
                is ManualFoodCreateResult.Failure -> return QuickSaveOutcome.Failure(manual.message)
            }
        }

        val sourceType = if (existingFood != null) "text_search" else "manual"
        val mergedComment = buildMergedFallbackComment(comment, quickTags, price, location)
        return when (
            val created = recordRepository.createRecordWithDetails(
                userId = userId,
                foodItemId = targetFood.id,
                rating = rating,
                comment = mergedComment,
                sourceType = sourceType,
                isPublic = isPublic,
                images = images,
                verdict = verdict,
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
                )
                cachedRecordDao.upsert(hydrated.toCachedEntity())
                QuickSaveOutcome.Synced(hydrated)
            }

            is FoodRecordCreateResult.Failure -> {
                if (created.reason == FoodRecordCreateFailureReason.NETWORK) {
                    val draft = draftRecordRepository.createDraft(
                        FoodRecordDraftCreateRequest(
                            userId = userId,
                            foodItemId = targetFood.id,
                            foodName = targetFood.name,
                            category = targetFood.category,
                            subcategory = targetFood.subcategory,
                            brand = targetFood.brand,
                            barcode = targetFood.barcode,
                            rating = rating,
                            comment = comment.trim(),
                            sourceType = sourceType,
                            isPublic = isPublic,
                        ),
                    )
                    draftSyncTrigger.scheduleDraftSync(draft.id)
                    QuickSaveOutcome.SavedToDraft(draft.id, "当前网络不可用，已保存到离线草稿。")
                } else {
                    QuickSaveOutcome.Failure(created.message)
                }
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
        val result = recordRepository.deleteRecord(recordId = recordId, userId = userId)
        if (result is FoodRecordDeleteResult.Success) {
            cachedRecordDao.deleteById(recordId)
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
        val avgRating = list.map { it.rating }.average()
        val displayImage = list.firstNotNullOfOrNull { it.displayImageUrl }
        val commonPrice = list.firstNotNullOfOrNull { it.price }
        val tags = list.flatMap { it.quickTags }.distinct().take(4)
        val searchBlob = buildString {
            append(latest.foodName)
            append(' ')
            latest.foodBrand?.let { append(it).append(' ') }
            append(latest.foodCategory).append(' ')
            latest.foodSubcategory?.let { append(it).append(' ') }
            list.forEach { r ->
                r.comment?.let { append(it).append(' ') }
                r.quickTags.forEach { append(it).append(' ') }
                r.location?.let { append(it).append(' ') }
            }
        }.lowercase(Locale.ROOT)
        SnackGroupSummary(
            foodItemId = latest.foodItemId,
            foodName = latest.foodName,
            foodBrand = latest.foodBrand,
            foodCategory = latest.foodCategory,
            foodSubcategory = latest.foodSubcategory,
            foodItemType = latest.foodItemType,
            displayImageUrl = displayImage,
            purchaseCount = list.size,
            averageRating = avgRating,
            latestVerdict = latest.verdict,
            latestComment = list.firstNotNullOfOrNull { it.comment?.takeIf(String::isNotBlank) },
            latestRecordTime = latest.recordTime,
            commonPrice = commonPrice,
            topTags = tags,
            records = list,
            searchBlob = searchBlob,
        )
    }
}

fun filterSnackGroups(
    groups: List<SnackGroupSummary>,
    query: String,
    verdictFilter: String? = null,
    categoryFilter: String? = null,
): List<SnackGroupSummary> {
    val normalizedQuery = query.trim().lowercase(Locale.ROOT)
    val tokens = normalizedQuery.split(Regex("\\s+")).filter(String::isNotBlank)
    return groups.filter { group ->
        val matchesVerdict = verdictFilter == null || group.latestVerdict == verdictFilter
        val matchesCategory = categoryFilter == null || group.foodCategory == categoryFilter
        val matchesQuery = tokens.isEmpty() || tokens.all { token -> group.searchBlob.contains(token) }
        matchesVerdict && matchesCategory && matchesQuery
    }
}

private fun FoodRecordHistoryItem.toCachedEntity(): CachedFoodRecordEntity {
    val blob = buildString {
        append(foodName).append(' ')
        foodBrand?.let { append(it).append(' ') }
        append(foodCategory).append(' ')
        foodSubcategory?.let { append(it).append(' ') }
        comment?.let { append(it).append(' ') }
        quickTags.forEach { append(it).append(' ') }
        location?.let { append(it).append(' ') }
    }.lowercase(Locale.ROOT)
    return CachedFoodRecordEntity(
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
        searchBlob = blob,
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
    images = primaryImageUrl?.let {
        listOf(FoodRecordImageAttachment(imageUrl = it, thumbnailUrl = primaryThumbnailUrl))
    }.orEmpty(),
    verdict = verdict,
    quickTags = quickTagsRaw.split(",").map(String::trim).filter(String::isNotBlank),
    price = price,
    location = location,
    updatedAt = updatedAt,
)
