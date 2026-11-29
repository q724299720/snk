package com.snk.server.api.dto;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record FoodRecordResponse(
	Long id,
	Long userId,
	Long foodItemId,
	String sourceType,
	boolean isPublic,
	short rating,
	String verdict,
	List<String> quickTags,
	String comment,
	BigDecimal price,
	String location,
	int likeCount,
	OffsetDateTime recordTime,
	OffsetDateTime createdAt,
	OffsetDateTime updatedAt,
	List<FoodRecordImageResponse> images
) {
}
