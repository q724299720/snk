package com.snk.app.data.food

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.MultipartBody
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

interface FoodSearchApi {
    @GET("/api/foods/search")
    suspend fun searchFoods(
        @Query("q") query: String,
        @Query("userId") userId: Long? = null,
    ): FoodSearchResponse

    @GET("/api/foods/barcode/{code}")
    suspend fun lookupByBarcode(
        @Path("code") code: String,
        @Query("userId") userId: Long?,
        @Header("Authorization") authorization: String?,
    ): FoodSearchItemResponse

    @GET("/api/foods/{foodItemId}/related")
    suspend fun getRelatedFoods(
        @Path("foodItemId") foodItemId: Long,
        @Query("limit") limit: Int = 5,
    ): FoodSearchResponse

    @POST("/api/foods/manual")
    suspend fun createManualFoodItem(
        @Body request: CreateManualFoodItemRequest,
    ): FoodSearchItemResponse

    @POST("/api/foods/{foodItemId}/report")
    suspend fun reportFoodItem(
        @Path("foodItemId") foodItemId: Long,
        @Body request: CreateFoodReportRequest,
    ): FoodReportResponse

    @Multipart
    @POST("/api/recognition/ocr")
    suspend fun recognizeByServerOcr(
        @Part file: MultipartBody.Part,
        @Part("clientRecognizedText") clientRecognizedText: String? = null,
    ): OcrRecognitionResponse
}

@Serializable
data class FoodSearchResponse(
    @SerialName("items")
    val items: List<FoodSearchItemResponse>,
    @SerialName("qualitySignal")
    val qualitySignal: String,
)

@Serializable
data class CreateManualFoodItemRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("name")
    val name: String,
    @SerialName("itemType")
    val itemType: String,
    @SerialName("category")
    val category: String,
    @SerialName("subcategory")
    val subcategory: String? = null,
    @SerialName("brand")
    val brand: String? = null,
    @SerialName("barcode")
    val barcode: String? = null,
    @SerialName("coverImageUrl")
    val coverImageUrl: String? = null,
)

@Serializable
data class FoodSearchItemResponse(
    @SerialName("id")
    val id: Long,
    @SerialName("name")
    val name: String,
    @SerialName("itemType")
    val itemType: String,
    @SerialName("category")
    val category: String,
    @SerialName("subcategory")
    val subcategory: String? = null,
    @SerialName("brand")
    val brand: String? = null,
    @SerialName("barcode")
    val barcode: String? = null,
    @SerialName("coverImageUrl")
    val coverImageUrl: String? = null,
    @SerialName("averageRating")
    val averageRating: Double? = null,
    @SerialName("auditStatus")
    val auditStatus: String = "approved",
)

@Serializable
data class OcrRecognitionResponse(
    @SerialName("recognizedText")
    val recognizedText: String = "",
    @SerialName("attemptedQueries")
    val attemptedQueries: List<String> = emptyList(),
    @SerialName("matchedQuery")
    val matchedQuery: String? = null,
    @SerialName("qualitySignal")
    val qualitySignal: String = "weak",
    @SerialName("items")
    val items: List<FoodSearchItemResponse> = emptyList(),
)

@Serializable
data class CreateFoodReportRequest(
    @SerialName("userId")
    val userId: Long,
    @SerialName("reason")
    val reason: String? = null,
)

@Serializable
data class FoodReportResponse(
    @SerialName("foodItemId")
    val foodItemId: Long,
    @SerialName("reportCount")
    val reportCount: Int,
    @SerialName("auditStatus")
    val auditStatus: String,
)
