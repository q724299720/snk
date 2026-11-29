package com.snk.server.api.dto;

import com.snk.server.domain.record.FoodRecordHistoryItem;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record FoodRecordHistoryResponse(
	Long id,
	Long userId,
	Long foodItemId,
	String foodName,
	String foodItemType,
	String foodCategory,
	String foodSubcategory,
	String foodBrand,
	String foodBarcode,
	String foodCoverImageUrl,
	String sourceType,
	boolean isPublic,
	short rating,
	String verdict,
	List<String> quickTags,
	String comment,
	BigDecimal price,
	String location,
	int likeCount,
	int commentCount,
	String latestComment,
	OffsetDateTime recordTime,
	OffsetDateTime createdAt,
	OffsetDateTime updatedAt,
	List<FoodRecordImageResponse> images
) {

	public static FoodRecordHistoryResponse from(FoodRecordHistoryItem item) {
		return new FoodRecordHistoryResponse(
			item.id(),
			item.userId(),
			item.foodItemId(),
			item.foodName(),
			item.foodItemType(),
			item.foodCategory(),
			item.foodSubcategory(),
			item.foodBrand(),
			item.foodBarcode(),
			item.foodCoverImageUrl(),
			item.sourceType(),
			item.isPublic(),
			item.rating(),
			item.verdict(),
			item.quickTags(),
			item.comment(),
			item.price(),
			item.location(),
			item.likeCount(),
			item.commentCount(),
			item.latestComment(),
			item.recordTime(),
			item.createdAt(),
			item.updatedAt(),
			item.images().stream()
				.map(FoodRecordImageResponse::from)
				.toList()
		);
	}
}
