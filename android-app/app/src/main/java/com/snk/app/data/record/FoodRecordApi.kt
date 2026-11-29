package com.snk.app.data.record

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface FoodRecordApi {
    @GET("/api/records")
    suspend fun listRecentRecords(
        @Query("userId") userId: Long,
        @Query("page") page: Int = 0,
        @Query("limit") limit: Int = 20,
    ): List<FoodRecordHistoryResponse>

    @GET("/api/records/sync")
    suspend fun syncRecords(
        @Query("userId") userId: Long,
        @Query("since") since: String? = null,
        @Query("limit") limit: Int = 200,
    ): FoodRecordSyncResponse

    @GET("/api/records/public")
    suspend fun listPublicRecords(
        @Query("limit") limit: Int = 10,
    ): List<FoodRecordHistoryResponse>

    @POST("/api/records")
    suspend fun createRecord(
        @Body request: CreateFoodRecordRequest,
    ): FoodRecordResponse

    @POST("/api/records/quick")
    suspend fun quickCreateRecord(
        @Body request: QuickCreateFoodRecordRequest,
    ): FoodRecordHistoryResponse

    @POST("/api/records/merge-food")
    suspend fun mergeUserFoodRecords(
        @Header("Authorization") authorization: String,
        @Body request: MergeUserFoodRecordsRequest,
    ): MergeUserFoodRecordsResponse

    @PUT("/api/records/{recordId}")
    suspend fun updateRecord(
        @Path("recordId") recordId: Long,
        @Body request: UpdateFoodRecordRequest,
    ): FoodRecordResponse

    @DELETE("/api/records/{recordId}")
    suspend fun deleteRecord(
        @Path("recordId") recordId: Long,
        @Query("userId") userId: Long,
    )

    @POST("/api/records/{recordId}/like")
    suspend fun likeRecord(
        @Path("recordId") recordId: Long,
    ): FoodRecordResponse

    @GET("/api/records/{recordId}/comments")
    suspend fun listRecordComments(
        @Path("recordId") recordId: Long,
        @Query("limit") limit: Int = 10,
    ): List<FoodRecordCommentResponse>

    @POST("/api/records/{recordId}/comments")
    suspend fun createRecordComment(
        @Path("recordId") recordId: Long,
        @Body request: CreateFoodRecordCommentRequest,
    ): FoodRecordCommentResponse

    @Multipart
    @POST("/api/upload/image")
    suspend fun uploadImage(
        @Part file: MultipartBody.Part,
    ): UploadImageResponse
}

@Serializable
data class CreateFoodRecordRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("foodItemId")
    val foodItemId: Long,
    @SerialName("sourceType")
    val sourceType: String,
    @SerialName("isPublic")
    val isPublic: Boolean,
    @SerialName("rating")
    val rating: Int,
    @SerialName("comment")
    val comment: String? = null,
    @SerialName("images")
    val images: List<FoodRecordImageRequest> = emptyList(),
    @SerialName("verdict")
    val verdict: String? = null,
    @SerialName("quickTags")
    val quickTags: List<String> = emptyList(),
    @SerialName("price")
    val price: Double? = null,
    @SerialName("location")
    val location: String? = null,
)

@Serializable
data class QuickCreateFoodRecordRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("foodItemId")
    val foodItemId: Long? = null,
    @SerialName("foodName")
    val foodName: String? = null,
    @SerialName("foodBrand")
    val foodBrand: String? = null,
    @SerialName("foodItemType")
    val foodItemType: String? = null,
    @SerialName("foodCategory")
    val foodCategory: String? = null,
    @SerialName("foodSubcategory")
    val foodSubcategory: String? = null,
    @SerialName("foodBarcode")
    val foodBarcode: String? = null,
    @SerialName("sourceType")
    val sourceType: String? = null,
    @SerialName("isPublic")
    val isPublic: Boolean = false,
    @SerialName("rating")
    val rating: Int,
    @SerialName("verdict")
    val verdict: String? = null,
    @SerialName("quickTags")
    val quickTags: List<String> = emptyList(),
    @SerialName("comment")
    val comment: String? = null,
    @SerialName("price")
    val price: Double? = null,
    @SerialName("location")
    val location: String? = null,
    @SerialName("images")
    val images: List<FoodRecordImageRequest> = emptyList(),
)

@Serializable
data class FoodRecordImageRequest(
    @SerialName("imageUrl")
    val imageUrl: String,
    @SerialName("thumbnailUrl")
    val thumbnailUrl: String? = null,
)

@Serializable
data class UpdateFoodRecordRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("rating")
    val rating: Int,
    @SerialName("comment")
    val comment: String? = null,
    @SerialName("isPublic")
    val isPublic: Boolean,
    @SerialName("images")
    val images: List<FoodRecordImageRequest> = emptyList(),
    @SerialName("verdict")
    val verdict: String? = null,
    @SerialName("quickTags")
    val quickTags: List<String>? = null,
    @SerialName("price")
    val price: Double? = null,
    @SerialName("location")
    val location: String? = null,
)

@Serializable
data class CreateFoodRecordCommentRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("content")
    val content: String,
)

@Serializable
data class FoodRecordImageResponse(
    @SerialName("imageUrl")
    val imageUrl: String,
    @SerialName("thumbnailUrl")
    val thumbnailUrl: String? = null,
)

@Serializable
data class FoodRecordCommentResponse(
    @SerialName("id")
    val id: Long,
    @SerialName("recordId")
    val recordId: Long,
    @SerialName("userId")
    val userId: Long,
    @SerialName("content")
    val content: String,
    @SerialName("createdAt")
    val createdAt: String,
)

@Serializable
data class FoodRecordHistoryResponse(
    @SerialName("id")
    val id: Long,
    @SerialName("userId")
    val userId: Long,
    @SerialName("foodItemId")
    val foodItemId: Long,
    @SerialName("foodName")
    val foodName: String,
    @SerialName("foodItemType")
    val foodItemType: String,
    @SerialName("foodCategory")
    val foodCategory: String,
    @SerialName("foodSubcategory")
    val foodSubcategory: String? = null,
    @SerialName("foodBrand")
    val foodBrand: String? = null,
    @SerialName("foodBarcode")
    val foodBarcode: String? = null,
    @SerialName("foodCoverImageUrl")
    val foodCoverImageUrl: String? = null,
    @SerialName("sourceType")
    val sourceType: String,
    @SerialName("isPublic")
    val isPublic: Boolean,
    @SerialName("rating")
    val rating: Int,
    @SerialName("verdict")
    val verdict: String? = null,
    @SerialName("quickTags")
    val quickTags: List<String> = emptyList(),
    @SerialName("comment")
    val comment: String? = null,
    @SerialName("price")
    val price: Double? = null,
    @SerialName("location")
    val location: String? = null,
    @SerialName("likeCount")
    val likeCount: Int = 0,
    @SerialName("commentCount")
    val commentCount: Int = 0,
    @SerialName("latestComment")
    val latestComment: String? = null,
    @SerialName("recordTime")
    val recordTime: String,
    @SerialName("createdAt")
    val createdAt: String,
    @SerialName("updatedAt")
    val updatedAt: String? = null,
    @SerialName("images")
    val images: List<FoodRecordImageResponse> = emptyList(),
)

@Serializable
data class FoodRecordSyncResponse(
    @SerialName("records")
    val records: List<FoodRecordHistoryResponse> = emptyList(),
    @SerialName("deletedIds")
    val deletedIds: List<Long> = emptyList(),
    @SerialName("serverTime")
    val serverTime: String,
    @SerialName("hasMore")
    val hasMore: Boolean = false,
)

@Serializable
data class FoodRecordResponse(
    @SerialName("id")
    val id: Long,
    @SerialName("userId")
    val userId: Long,
    @SerialName("foodItemId")
    val foodItemId: Long,
    @SerialName("sourceType")
    val sourceType: String,
    @SerialName("isPublic")
    val isPublic: Boolean,
    @SerialName("rating")
    val rating: Int,
    @SerialName("verdict")
    val verdict: String? = null,
    @SerialName("quickTags")
    val quickTags: List<String> = emptyList(),
    @SerialName("comment")
    val comment: String? = null,
    @SerialName("price")
    val price: Double? = null,
    @SerialName("location")
    val location: String? = null,
    @SerialName("likeCount")
    val likeCount: Int = 0,
    @SerialName("recordTime")
    val recordTime: String,
    @SerialName("createdAt")
    val createdAt: String,
    @SerialName("updatedAt")
    val updatedAt: String? = null,
    @SerialName("images")
    val images: List<FoodRecordImageResponse> = emptyList(),
)

@Serializable
data class UploadImageResponse(
    @SerialName("resourceUrl")
    val resourceUrl: String,
    @SerialName("thumbnailUrl")
    val thumbnailUrl: String? = null,
)

@Serializable
data class MergeUserFoodRecordsRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("sourceFoodItemId")
    val sourceFoodItemId: Long,
    @SerialName("targetFoodItemId")
    val targetFoodItemId: Long,
)

@Serializable
data class MergeUserFoodRecordsResponse(
    @SerialName("migratedRecordCount")
    val migratedRecordCount: Int,
    @SerialName("targetFoodItemId")
    val targetFoodItemId: Long,
)
