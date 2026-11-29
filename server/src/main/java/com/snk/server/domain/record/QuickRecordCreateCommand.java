package com.snk.server.domain.record;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record QuickRecordCreateCommand(
	Long userId,
	Long foodItemId,
	String foodName,
	String foodBrand,
	String foodItemType,
	String foodCategory,
	String foodSubcategory,
	String foodBarcode,
	String sourceType,
	boolean isPublic,
	short rating,
	String verdict,
	List<String> quickTags,
	String comment,
	BigDecimal price,
	String location,
	OffsetDateTime recordTime,
	List<FoodRecordImageValue> images
) {

	public QuickRecordCreateCommand(
		Long userId,
		Long foodItemId,
		String foodName,
		String foodBrand,
		String foodItemType,
		String foodCategory,
		String foodSubcategory,
		String sourceType,
		boolean isPublic,
		short rating,
		String verdict,
		List<String> quickTags,
		String comment,
		BigDecimal price,
		String location,
		OffsetDateTime recordTime,
		List<FoodRecordImageValue> images
	) {
		this(
			userId,
			foodItemId,
			foodName,
			foodBrand,
			foodItemType,
			foodCategory,
			foodSubcategory,
			null,
			sourceType,
			isPublic,
			rating,
			verdict,
			quickTags,
			comment,
			price,
			location,
			recordTime,
			images
		);
	}
}
