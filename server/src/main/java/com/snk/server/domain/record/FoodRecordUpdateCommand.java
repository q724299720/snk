package com.snk.server.domain.record;

import java.math.BigDecimal;
import java.util.List;

public record FoodRecordUpdateCommand(
	Long recordId,
	Long userId,
	short rating,
	String comment,
	boolean isPublic,
	List<FoodRecordImageValue> images,
	String verdict,
	List<String> quickTags,
	BigDecimal price,
	String location
) {

	public FoodRecordUpdateCommand(
		Long recordId,
		Long userId,
		short rating,
		String comment,
		boolean isPublic,
		List<FoodRecordImageValue> images
	) {
		this(recordId, userId, rating, comment, isPublic, images, null, null, null, null);
	}
}
