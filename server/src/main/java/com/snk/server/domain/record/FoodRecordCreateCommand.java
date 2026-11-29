package com.snk.server.domain.record;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record FoodRecordCreateCommand(
	Long userId,
	Long foodItemId,
	String sourceType,
	boolean isPublic,
	short rating,
	String comment,
	OffsetDateTime recordTime,
	List<FoodRecordImageValue> images,
	String verdict,
	List<String> quickTags,
	BigDecimal price,
	String location
) {

	public FoodRecordCreateCommand(
		Long userId,
		Long foodItemId,
		String sourceType,
		boolean isPublic,
		short rating,
		String comment,
		OffsetDateTime recordTime,
		List<FoodRecordImageValue> images
	) {
		this(userId, foodItemId, sourceType, isPublic, rating, comment, recordTime, images, null, List.of(), null, null);
	}
}
