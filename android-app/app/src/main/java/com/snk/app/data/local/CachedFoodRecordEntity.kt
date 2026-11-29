package com.snk.app.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "cached_food_records",
    indices = [
        Index(value = ["user_id", "record_time"]),
        Index(value = ["user_id", "food_item_id"]),
    ],
)
data class CachedFoodRecordEntity(
    @PrimaryKey
    val id: Long,
    @ColumnInfo(name = "user_id")
    val userId: Long,
    @ColumnInfo(name = "food_item_id")
    val foodItemId: Long,
    @ColumnInfo(name = "food_name")
    val foodName: String,
    @ColumnInfo(name = "food_item_type")
    val foodItemType: String,
    @ColumnInfo(name = "food_category")
    val foodCategory: String,
    @ColumnInfo(name = "food_subcategory")
    val foodSubcategory: String?,
    @ColumnInfo(name = "food_brand")
    val foodBrand: String?,
    @ColumnInfo(name = "food_barcode")
    val foodBarcode: String? = null,
    @ColumnInfo(name = "food_cover_image_url")
    val foodCoverImageUrl: String?,
    @ColumnInfo(name = "source_type")
    val sourceType: String,
    @ColumnInfo(name = "is_public")
    val isPublic: Boolean,
    val rating: Int,
    val verdict: String,
    @ColumnInfo(name = "quick_tags")
    val quickTagsRaw: String,
    val comment: String?,
    val price: Double?,
    val location: String?,
    @ColumnInfo(name = "like_count")
    val likeCount: Int,
    @ColumnInfo(name = "record_time")
    val recordTime: String,
    @ColumnInfo(name = "created_at")
    val createdAt: String,
    @ColumnInfo(name = "updated_at")
    val updatedAt: String,
    @ColumnInfo(name = "primary_image_url")
    val primaryImageUrl: String?,
    @ColumnInfo(name = "primary_thumbnail_url")
    val primaryThumbnailUrl: String?,
    @ColumnInfo(name = "images_serialized", defaultValue = "")
    val imagesSerialized: String = "",
    @ColumnInfo(name = "search_blob")
    val searchBlob: String,
    @ColumnInfo(name = "pinyin_blob", defaultValue = "")
    val pinyinBlob: String = "",
)
