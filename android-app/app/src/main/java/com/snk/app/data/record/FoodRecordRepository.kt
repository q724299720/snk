package com.snk.app.data.record

import android.util.Log
import com.snk.app.data.food.FoodSearchItem
import java.io.IOException
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException

class FoodRecordRepository(
    private val api: FoodRecordApi,
    private val installationId: suspend () -> String,
) : RemoteFoodRecordWriter {
    suspend fun listRecentRecords(
        userId: Long,
        limit: Int = 10,
    ): FoodRecordHistoryResult = listRecentRecords(userId, 0, limit)

    suspend fun listRecentRecords(
        userId: Long,
        page: Int,
        limit: Int = 20,
    ): FoodRecordHistoryResult {
        if (userId <= 0L) {
            return FoodRecordHistoryResult.Failure("游客身份尚未完成初始化。")
        }

        return try {
            FoodRecordHistoryResult.Success(
                api.listRecentRecords(userId, page, limit).map(FoodRecordHistoryResponse::toModel),
            )
        } catch (exception: Exception) {
            FoodRecordHistoryResult.Failure(exception.asHistoryMessage())
        }
    }

    suspend fun syncRecords(
        userId: Long,
        since: String? = null,
        limit: Int = 200,
    ): FoodRecordSyncResult {
        if (userId <= 0L) {
            return FoodRecordSyncResult.Failure("游客身份尚未完成初始化。")
        }

        return try {
            val response = api.syncRecords(userId = userId, since = since, limit = limit)
            FoodRecordSyncResult.Success(
                records = response.records.map(FoodRecordHistoryResponse::toModel),
                deletedIds = response.deletedIds,
                serverTime = response.serverTime,
                isFullSnapshot = since == null,
                hasMore = response.hasMore,
            )
        } catch (httpException: HttpException) {
            if (httpException.code() == 404) {
                fallbackFullSyncFromPagedRecords(userId)
            } else {
                FoodRecordSyncResult.Failure(httpException.asHistoryMessage())
            }
        } catch (exception: Exception) {
            FoodRecordSyncResult.Failure(exception.asHistoryMessage())
        }
    }

    private suspend fun fallbackFullSyncFromPagedRecords(userId: Long): FoodRecordSyncResult {
        return try {
            val collected = mutableListOf<FoodRecordHistoryItem>()
            var page = 0
            val pageSize = 40
            while (page < 5) {
                val batch = api.listRecentRecords(userId = userId, page = page, limit = pageSize)
                    .map(FoodRecordHistoryResponse::toModel)
                collected.addAll(batch)
                if (batch.size < pageSize) {
                    break
                }
                page++
            }
            FoodRecordSyncResult.Success(
                records = collected,
                deletedIds = emptyList(),
                serverTime = null,
                isFullSnapshot = true,
                hasMore = false,
            )
        } catch (exception: Exception) {
            FoodRecordSyncResult.Failure(exception.asHistoryMessage())
        }
    }

    suspend fun listPublicRecords(limit: Int = 10): FoodRecordHistoryResult {
        return try {
            FoodRecordHistoryResult.Success(
                api.listPublicRecords(limit).map(FoodRecordHistoryResponse::toModel),
            )
        } catch (exception: Exception) {
            FoodRecordHistoryResult.Failure(exception.asHistoryMessage())
        }
    }

    override suspend fun createRecord(
        userId: Long,
        foodItemId: Long,
        rating: Int,
        comment: String,
        sourceType: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
    ): FoodRecordCreateResult = createRecordWithDetails(
        userId = userId,
        foodItemId = foodItemId,
        rating = rating,
        comment = comment,
        sourceType = sourceType,
        isPublic = isPublic,
        images = images,
        verdict = null,
        quickTags = emptyList(),
        price = null,
        location = null,
    )

    suspend fun createRecordWithDetails(
        userId: Long,
        foodItemId: Long,
        rating: Int,
        comment: String,
        sourceType: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment>,
        verdict: String? = null,
        quickTags: List<String> = emptyList(),
        price: Double? = null,
        location: String? = null,
    ): FoodRecordCreateResult {
        if (rating !in 1..5) {
            return FoodRecordCreateResult.Failure(
                reason = FoodRecordCreateFailureReason.UNKNOWN,
                message = "评分必须在 1 到 5 之间。",
            )
        }
        val normalizedComment = comment.trim()
        if (normalizedComment.length > MAX_RECORD_COMMENT_LENGTH) {
            return FoodRecordCreateResult.Failure(
                reason = FoodRecordCreateFailureReason.UNKNOWN,
                message = "备注最长支持 500 个字符，请缩短后再保存。",
            )
        }

        return try {
            val response = api.createRecord(
                CreateFoodRecordRequest(
                    userId = userId,
                    foodItemId = foodItemId,
                    sourceType = sourceType,
                    isPublic = isPublic,
                    rating = rating,
                    comment = normalizedComment.ifBlank { null },
                    images = images.map {
                        FoodRecordImageRequest(
                            imageUrl = it.imageUrl,
                            thumbnailUrl = it.thumbnailUrl,
                        )
                    },
                    verdict = verdict,
                    quickTags = quickTags,
                    price = price,
                    location = location?.trim()?.ifBlank { null },
                ),
            )
            FoodRecordCreateResult.Success(
                recordId = response.id,
                recordTime = response.recordTime,
                likeCount = response.likeCount,
            )
        } catch (exception: Exception) {
            FoodRecordCreateResult.Failure(
                reason = exception.asFailureReason(),
                message = exception.asUserFacingMessage(),
            )
        }
    }

    suspend fun quickCreateRecord(
        request: QuickCreateFoodRecordRequest,
    ): QuickRecordCreateResult {
        if (request.rating !in 1..5) {
            return QuickRecordCreateResult.Failure(
                reason = FoodRecordCreateFailureReason.UNKNOWN,
                message = "评分必须在 1 到 5 之间。",
            )
        }
        val normalizedComment = request.comment?.trim().orEmpty()
        if (normalizedComment.length > MAX_RECORD_COMMENT_LENGTH) {
            return QuickRecordCreateResult.Failure(
                reason = FoodRecordCreateFailureReason.UNKNOWN,
                message = "备注最长支持 500 个字符，请缩短后再保存。",
            )
        }
        return try {
            val response = api.quickCreateRecord(
                request.copy(
                    comment = normalizedComment.ifBlank { null },
                    location = request.location?.trim()?.ifBlank { null },
                ),
            )
            QuickRecordCreateResult.Success(response.toModel())
        } catch (httpException: HttpException) {
            if (httpException.code() == 404) {
                QuickRecordCreateResult.EndpointNotSupported
            } else {
                QuickRecordCreateResult.Failure(
                    reason = FoodRecordCreateFailureReason.SERVER,
                    message = httpException.asUserFacingMessage(),
                )
            }
        } catch (exception: Exception) {
            QuickRecordCreateResult.Failure(
                reason = exception.asFailureReason(),
                message = exception.asUserFacingMessage(),
            )
        }
    }

    suspend fun updateRecord(
        recordId: Long,
        userId: Long,
        rating: Int,
        comment: String,
        isPublic: Boolean,
        images: List<FoodRecordImageAttachment> = emptyList(),
        verdict: String? = null,
        quickTags: List<String>? = null,
        price: Double? = null,
        location: String? = null,
    ): FoodRecordUpdateResult {
        if (recordId <= 0L || userId <= 0L) {
            return FoodRecordUpdateResult.Failure("记录或游客身份无效，暂时无法保存修改。")
        }
        if (rating !in 1..5) {
            return FoodRecordUpdateResult.Failure("评分必须在 1 到 5 之间。")
        }
        val normalizedComment = comment.trim()
        if (normalizedComment.length > MAX_RECORD_COMMENT_LENGTH) {
            return FoodRecordUpdateResult.Failure("备注最长支持 500 个字符，请缩短后再保存。")
        }

        return try {
            val response = api.updateRecord(
                recordId = recordId,
                request = UpdateFoodRecordRequest(
                    userId = userId,
                    rating = rating,
                    comment = normalizedComment.ifBlank { null },
                    isPublic = isPublic,
                    images = images.map {
                        FoodRecordImageRequest(
                            imageUrl = it.imageUrl,
                            thumbnailUrl = it.thumbnailUrl,
                        )
                    },
                    verdict = verdict,
                    quickTags = quickTags,
                    price = price,
                    location = location?.trim()?.ifBlank { null },
                ),
            )
            FoodRecordUpdateResult.Success(
                recordId = response.id,
                rating = response.rating,
                comment = response.comment,
                isPublic = response.isPublic,
                verdict = response.verdict ?: deriveVerdictFromRating(response.rating),
                quickTags = response.quickTags,
                price = response.price,
                location = response.location,
                updatedAt = response.updatedAt ?: response.createdAt,
            )
        } catch (exception: Exception) {
            FoodRecordUpdateResult.Failure(exception.asUpdateMessage())
        }
    }

    suspend fun deleteRecord(
        recordId: Long,
        userId: Long,
    ): FoodRecordDeleteResult {
        if (recordId <= 0L || userId <= 0L) {
            return FoodRecordDeleteResult.Failure("记录或用户信息无效。")
        }

        return try {
            api.deleteRecord(recordId, userId)
            FoodRecordDeleteResult.Success
        } catch (exception: Exception) {
            FoodRecordDeleteResult.Failure(exception.asDeleteMessage())
        }
    }

    suspend fun mergeUserFoodRecords(
        userId: Long,
        sourceFoodItemId: Long,
        targetFoodItemId: Long,
    ): FoodMergeResult {
        if (userId <= 0L || sourceFoodItemId <= 0L || targetFoodItemId <= 0L || sourceFoodItemId == targetFoodItemId) {
            return FoodMergeResult.Failure("合并参数无效。")
        }
        return try {
            val res = api.mergeUserFoodRecords(
                authorization = "Bearer ${installationId()}",
                request = MergeUserFoodRecordsRequest(
                    userId = userId,
                    sourceFoodItemId = sourceFoodItemId,
                    targetFoodItemId = targetFoodItemId,
                ),
            )
            FoodMergeResult.Success(res.migratedRecordCount)
        } catch (http: HttpException) {
            when (http.code()) {
                401, 403 -> FoodMergeResult.Failure("当前手机无法验证此账号，请在原手机上合并记录。")
                404 -> FoodMergeResult.Failure("未找到合并接口或对应的零食。")
                else -> FoodMergeResult.Failure("合并失败，请稍后重试。")
            }
        } catch (_: Exception) {
            FoodMergeResult.Failure("网络不可用，暂时无法合并。")
        }
    }

    suspend fun likeRecord(recordId: Long): FoodRecordLikeResult {
        return try {
            val response = api.likeRecord(recordId)
            FoodRecordLikeResult.Success(
                likeCount = response.likeCount,
            )
        } catch (exception: Exception) {
            FoodRecordLikeResult.Failure(
                reason = exception.asLikeFailureReason(),
                message = exception.asUserFacingMessage(),
            )
        }
    }

    suspend fun listRecordComments(
        recordId: Long,
        limit: Int = 10,
    ): FoodRecordCommentsResult {
        if (recordId <= 0L) {
            return FoodRecordCommentsResult.Failure("记录不存在，暂时无法查看评论。")
        }

        return try {
            FoodRecordCommentsResult.Success(
                api.listRecordComments(recordId, limit).map(FoodRecordCommentResponse::toModel),
            )
        } catch (exception: Exception) {
            FoodRecordCommentsResult.Failure(exception.asCommentMessage())
        }
    }

    suspend fun createRecordComment(
        recordId: Long,
        userId: Long,
        content: String,
    ): FoodRecordCommentCreateResult {
        val normalizedContent = content.trim()
        if (recordId <= 0L || userId <= 0L) {
            return FoodRecordCommentCreateResult.Failure("游客身份或记录信息无效，暂时无法评论。")
        }
        if (normalizedContent.isBlank()) {
            return FoodRecordCommentCreateResult.Failure("评论不能为空。")
        }
        if (normalizedContent.length > MAX_RECORD_COMMENT_LENGTH) {
            return FoodRecordCommentCreateResult.Failure("评论最长支持 500 个字符，请缩短后再发送。")
        }

        return try {
            FoodRecordCommentCreateResult.Success(
                api.createRecordComment(
                    recordId = recordId,
                    request = CreateFoodRecordCommentRequest(
                        userId = userId,
                        content = normalizedContent,
                    ),
                ).toModel(),
            )
        } catch (exception: Exception) {
            FoodRecordCommentCreateResult.Failure(exception.asCommentMessage())
        }
    }

    suspend fun uploadRecordImage(
        imageBytes: ByteArray,
        fileName: String,
        contentType: String,
    ): RecordImageUploadResult {
        if (imageBytes.isEmpty()) {
            return RecordImageUploadResult.Failure("没有可上传的图片内容。")
        }

        return try {
            val requestBody = imageBytes.toRequestBody(contentType.toMediaTypeOrNull())
            val response = api.uploadImage(
                MultipartBody.Part.createFormData("file", fileName, requestBody),
            )
            RecordImageUploadResult.Success(
                FoodRecordImageAttachment(
                    imageUrl = response.resourceUrl,
                    thumbnailUrl = response.thumbnailUrl,
                ),
            )
        } catch (exception: Exception) {
            RecordImageUploadResult.Failure(exception.asImageUploadMessage())
        }
    }
}

fun deriveVerdictFromRating(rating: Int): String = when {
    rating >= 4 -> VERDICT_REPURCHASE
    rating <= 2 -> VERDICT_AVOID
    else -> VERDICT_NEUTRAL
}

const val VERDICT_REPURCHASE = "repurchase"
const val VERDICT_NEUTRAL = "neutral"
const val VERDICT_AVOID = "avoid"
const val VERDICT_WISHLIST = "wishlist"

private fun Exception.asUpdateMessage(): String = when (this) {
    is IOException -> "无法连接服务端，修改暂时没有保存成功。"
    is HttpException -> "服务端拒绝了这次记录修改。"
    else -> "保存修改失败，请稍后重试。"
}

private const val MAX_RECORD_COMMENT_LENGTH = 500

data class FoodRecordImageAttachment(
    val imageUrl: String,
    val thumbnailUrl: String?,
)

data class FoodRecordHistoryItem(
    val id: Long,
    val userId: Long,
    val foodItemId: Long,
    val foodName: String,
    val foodItemType: String,
    val foodCategory: String,
    val foodSubcategory: String?,
    val foodBrand: String?,
    val foodCoverImageUrl: String?,
    val sourceType: String,
    val isPublic: Boolean,
    val rating: Int,
    val comment: String?,
    val likeCount: Int,
    val recordTime: String,
    val createdAt: String,
    val images: List<FoodRecordImageAttachment>,
    val verdict: String = deriveVerdictFromRating(rating),
    val quickTags: List<String> = emptyList(),
    val price: Double? = null,
    val location: String? = null,
    val updatedAt: String = createdAt,
    val commentCount: Int = 0,
    val latestComment: String? = null,
    val foodBarcode: String? = null,
) {
    val displayImageUrl: String?
        get() = images.firstOrNull()?.thumbnailUrl
            ?: images.firstOrNull()?.imageUrl
            ?: foodCoverImageUrl
}

data class FoodRecordComment(
    val id: Long,
    val recordId: Long,
    val userId: Long,
    val content: String,
    val createdAt: String,
)

fun FoodRecordHistoryItem.toFoodSearchItem(): FoodSearchItem = FoodSearchItem(
    id = foodItemId,
    name = foodName,
    itemType = foodItemType,
    category = foodCategory,
    subcategory = foodSubcategory,
    brand = foodBrand,
    barcode = foodBarcode,
    coverImageUrl = foodCoverImageUrl,
    averageRating = null,
    auditStatus = "approved",
)

sealed interface FoodRecordHistoryResult {
    data class Success(
        val items: List<FoodRecordHistoryItem>,
    ) : FoodRecordHistoryResult

    data class Failure(val message: String) : FoodRecordHistoryResult
}

sealed interface FoodRecordSyncResult {
    data class Success(
        val records: List<FoodRecordHistoryItem>,
        val deletedIds: List<Long>,
        val serverTime: String?,
        val isFullSnapshot: Boolean,
        val hasMore: Boolean,
    ) : FoodRecordSyncResult

    data class Failure(val message: String) : FoodRecordSyncResult
}

sealed interface QuickRecordCreateResult {
    data class Success(val item: FoodRecordHistoryItem) : QuickRecordCreateResult
    data object EndpointNotSupported : QuickRecordCreateResult
    data class Failure(
        val reason: FoodRecordCreateFailureReason,
        val message: String,
    ) : QuickRecordCreateResult
}

sealed interface RecordImageUploadResult {
    data class Success(val image: FoodRecordImageAttachment) : RecordImageUploadResult

    data class Failure(val message: String) : RecordImageUploadResult
}

enum class FoodRecordCreateFailureReason {
    NETWORK,
    SERVER,
    UNKNOWN,
}

sealed interface FoodRecordCreateResult {
    data class Success(
        val recordId: Long,
        val recordTime: String,
        val likeCount: Int,
    ) : FoodRecordCreateResult

    data class Failure(
        val reason: FoodRecordCreateFailureReason,
        val message: String,
    ) : FoodRecordCreateResult
}

sealed interface FoodRecordUpdateResult {
    data class Success(
        val recordId: Long,
        val rating: Int,
        val comment: String?,
        val isPublic: Boolean,
        val verdict: String = deriveVerdictFromRating(rating),
        val quickTags: List<String> = emptyList(),
        val price: Double? = null,
        val location: String? = null,
        val updatedAt: String = "",
    ) : FoodRecordUpdateResult

    data class Failure(val message: String) : FoodRecordUpdateResult
}

enum class FoodRecordLikeFailureReason {
    NETWORK,
    SERVER,
    UNKNOWN,
}

sealed interface FoodRecordDeleteResult {
    data object Success : FoodRecordDeleteResult

    data class Failure(val message: String) : FoodRecordDeleteResult
}

sealed interface FoodMergeResult {
    data class Success(val migratedCount: Int) : FoodMergeResult

    data class Failure(val message: String) : FoodMergeResult
}

sealed interface FoodRecordLikeResult {
    data class Success(
        val likeCount: Int,
    ) : FoodRecordLikeResult

    data class Failure(
        val reason: FoodRecordLikeFailureReason,
        val message: String,
    ) : FoodRecordLikeResult
}

sealed interface FoodRecordCommentsResult {
    data class Success(
        val comments: List<FoodRecordComment>,
    ) : FoodRecordCommentsResult

    data class Failure(val message: String) : FoodRecordCommentsResult
}

sealed interface FoodRecordCommentCreateResult {
    data class Success(
        val comment: FoodRecordComment,
    ) : FoodRecordCommentCreateResult

    data class Failure(val message: String) : FoodRecordCommentCreateResult
}

private fun FoodRecordHistoryResponse.toModel(): FoodRecordHistoryItem = FoodRecordHistoryItem(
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
    images = images.map {
        FoodRecordImageAttachment(
            imageUrl = it.imageUrl,
            thumbnailUrl = it.thumbnailUrl,
        )
    },
    verdict = verdict ?: deriveVerdictFromRating(rating),
    quickTags = quickTags,
    price = price,
    location = location,
    updatedAt = updatedAt ?: createdAt,
    commentCount = commentCount,
    latestComment = latestComment,
    foodBarcode = foodBarcode,
)

private fun FoodRecordCommentResponse.toModel(): FoodRecordComment = FoodRecordComment(
    id = id,
    recordId = recordId,
    userId = userId,
    content = content,
    createdAt = createdAt,
)

private fun Exception.asUserFacingMessage(): String = when (this) {
    is IOException -> "无法连接服务端，记录暂时没有提交成功。"
    is HttpException -> "服务端拒绝了这次记录提交。"
    else -> "保存记录失败，请稍后重试。"
}

private fun Exception.asHistoryMessage(): String = when (this) {
    is IOException -> "无法连接服务端，暂时拉取不到历史记录。"
    is HttpException -> "服务端暂时无法返回历史记录。"
    else -> "加载历史记录失败，请稍后重试。"
}

private fun Exception.asFailureReason(): FoodRecordCreateFailureReason = when (this) {
    is IOException -> FoodRecordCreateFailureReason.NETWORK
    is HttpException -> FoodRecordCreateFailureReason.SERVER
    else -> FoodRecordCreateFailureReason.UNKNOWN
}

private fun Exception.asLikeFailureReason(): FoodRecordLikeFailureReason = when (this) {
    is IOException -> FoodRecordLikeFailureReason.NETWORK
    is HttpException -> FoodRecordLikeFailureReason.SERVER
    else -> FoodRecordLikeFailureReason.UNKNOWN
}

private fun Exception.asImageUploadMessage(): String = when (this) {
    is IOException -> "无法连接服务端上传图片，请稍后重试。"
    is HttpException -> {
        val body = response()?.errorBody()?.string()
        Log.w("SnkUpload", "Image upload rejected: code=${response()?.code()} body=$body")
        if (body != null) "服务端拒绝了这张图片: $body" else "服务端拒绝了这张图片，请更换图片后重试。"
    }
    else -> "图片上传失败，请稍后重试。"
}

private fun Exception.asDeleteMessage(): String = when (this) {
    is IOException -> "无法连接服务端，暂时无法删除记录。"
    is HttpException -> "服务端拒绝了这次删除请求。"
    else -> "删除记录失败，请稍后重试。"
}

private fun Exception.asCommentMessage(): String = when (this) {
    is IOException -> "无法连接服务端，暂时无法同步评论。"
    is HttpException -> "服务端拒绝了这次评论操作。"
    else -> "评论操作失败，请稍后重试。"
}
