package com.snk.app.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.snk.app.SnkApplication
import com.snk.app.data.draft.DraftFailureReason
import com.snk.app.data.draft.DraftRecordRepository
import com.snk.app.data.food.FoodSearchItem
import com.snk.app.data.record.FoodRecordCreateFailureReason
import com.snk.app.data.record.FoodRecordImageAttachment
import com.snk.app.data.record.QuickSaveOutcome
import com.snk.app.data.record.RecordImageUploadResult
import java.io.File

class DraftSyncWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val draftId = inputData.getLong(KEY_DRAFT_ID, -1L)
        if (draftId <= 0) {
            return Result.failure()
        }

        val application = applicationContext as? SnkApplication ?: return Result.failure()
        val container = application.container
        val draft = container.draftRecordRepository.getDraftPayload(draftId) ?: return Result.success()

        container.draftRecordRepository.markSyncing(draftId)

        // 1. Silently upload any locally staged compressed images first
        val uploadedImages = mutableListOf<FoodRecordImageAttachment>()
        for (path in draft.localImagePaths) {
            val file = File(path)
            if (!file.exists() || !file.canRead()) {
                continue
            }
            val bytes = runCatching { file.readBytes() }.getOrNull() ?: continue
            when (
                val uploadResult = container.foodRecordRepository.uploadRecordImage(
                    imageBytes = bytes,
                    fileName = file.name,
                    contentType = "image/jpeg",
                )
            ) {
                is RecordImageUploadResult.Success -> uploadedImages.add(uploadResult.image)
                is RecordImageUploadResult.Failure -> {
                    return handleFailure(
                        draftId = draftId,
                        retryCount = draft.retryCount,
                        reason = FoodRecordCreateFailureReason.NETWORK,
                        message = uploadResult.message,
                        repository = container.draftRecordRepository,
                    )
                }
            }
        }

        // 2. Submit via unified quickSaveRecord (handles BOTH existing and brand-new snacks!)
        val existingFood = if (!draft.isNewFood && draft.foodItemId > 0L) {
            FoodSearchItem(
                id = draft.foodItemId,
                name = draft.foodName,
                itemType = "packaged_product",
                category = draft.category,
                subcategory = draft.subcategory,
                brand = draft.brand,
                barcode = draft.barcode,
                coverImageUrl = null,
                averageRating = null,
                auditStatus = "approved",
            )
        } else {
            null
        }

        val outcome = container.snackBookRepository.syncDraftToRemote(
            draftId = draftId,
            userId = draft.userId,
            existingFood = existingFood,
            foodName = draft.foodName,
            foodBrand = draft.brand.orEmpty(),
            foodCategory = draft.category,
            foodSubcategory = draft.subcategory.orEmpty(),
            foodBarcode = draft.barcode.orEmpty(),
            rating = draft.rating,
            verdict = draft.verdict,
            quickTags = draft.quickTags,
            comment = draft.comment,
            price = draft.price,
            location = draft.location.orEmpty(),
            isPublic = draft.isPublic,
            images = uploadedImages,
        )

        return when (outcome) {
            is QuickSaveOutcome.Synced -> {
                container.draftRecordRepository.markSynced(
                    draftId = draftId,
                    retryCount = draft.retryCount,
                    remoteRecordId = outcome.item.id,
                    remoteRecordTime = outcome.item.recordTime,
                )
                // Clean up temporary local draft media files after confirmed remote sync
                draft.localImagePaths.forEach { runCatching { File(it).delete() } }
                Result.success()
            }

            is QuickSaveOutcome.SavedToDraft -> {
                handleFailure(
                    draftId = draftId,
                    retryCount = draft.retryCount,
                    reason = FoodRecordCreateFailureReason.NETWORK,
                    message = outcome.message,
                    repository = container.draftRecordRepository,
                )
            }

            is QuickSaveOutcome.Failure -> {
                handleFailure(
                    draftId = draftId,
                    retryCount = draft.retryCount,
                    reason = FoodRecordCreateFailureReason.SERVER,
                    message = outcome.message,
                    repository = container.draftRecordRepository,
                )
            }
        }
    }

    private suspend fun handleFailure(
        draftId: Long,
        retryCount: Int,
        reason: FoodRecordCreateFailureReason,
        message: String,
        repository: DraftRecordRepository,
    ): Result {
        return when (reason) {
            FoodRecordCreateFailureReason.NETWORK -> {
                val nextRetryCount = retryCount + 1
                if (nextRetryCount >= DraftSyncScheduler.MAX_AUTO_RETRY_COUNT) {
                    repository.markFailed(
                        draftId = draftId,
                        retryCount = nextRetryCount,
                        failureReason = DraftFailureReason.NETWORK,
                        failureMessage = "已达到自动补传上限，请手动重试。",
                    )
                    Result.success()
                } else {
                    repository.markRetryPending(
                        draftId = draftId,
                        retryCount = nextRetryCount,
                        failureReason = DraftFailureReason.NETWORK,
                        failureMessage = "网络恢复后会自动重试（$nextRetryCount/${DraftSyncScheduler.MAX_AUTO_RETRY_COUNT}）。",
                    )
                    Result.retry()
                }
            }

            FoodRecordCreateFailureReason.SERVER -> {
                repository.markFailed(
                    draftId = draftId,
                    retryCount = retryCount,
                    failureReason = DraftFailureReason.SERVICE,
                    failureMessage = message,
                )
                Result.success()
            }

            FoodRecordCreateFailureReason.UNKNOWN -> {
                repository.markFailed(
                    draftId = draftId,
                    retryCount = retryCount,
                    failureReason = DraftFailureReason.UNKNOWN,
                    failureMessage = message,
                )
                Result.success()
            }
        }
    }

    companion object {
        const val KEY_DRAFT_ID = "draft_id"
    }
}
