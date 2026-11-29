package com.snk.server.domain.record;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record FoodRecordHistoryItem(
	Long id,
	Long userId,
	Long foodItemId,
	String foodName,
	String foodItemType,
	String foodCategory,
	String foodSubcategory,
	String foodBrand,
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
	List<FoodRecordImageValue> images
) {

	public FoodRecordHistoryItem(
		Long id,
		Long userId,
		Long foodItemId,
		String foodName,
		String foodItemType,
		String foodCategory,
		String foodSubcategory,
		String foodBrand,
		String foodCoverImageUrl,
		String sourceType,
		boolean isPublic,
		short rating,
		String comment,
		int likeCount,
		OffsetDateTime recordTime,
		OffsetDateTime createdAt,
		List<FoodRecordImageValue> images
	) {
		this(
			id,
			userId,
			foodItemId,
			foodName,
			foodItemType,
			foodCategory,
			foodSubcategory,
			foodBrand,
			foodCoverImageUrl,
			sourceType,
			isPublic,
			rating,
			rating >= 4 ? "repurchase" : (rating <= 2 ? "avoid" : "neutral"),
			List.of(),
			comment,
			null,
			null,
			likeCount,
			0,
			null,
			recordTime,
			createdAt,
			createdAt,
			images
		);
	}
}
