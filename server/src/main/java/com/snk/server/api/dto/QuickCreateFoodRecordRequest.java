package com.snk.server.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record QuickCreateFoodRecordRequest(
	@NotNull(message = "userId is required")
	Long userId,
	Long foodItemId,
	@Size(max = 255, message = "foodName must be at most 255 characters")
	String foodName,
	@Size(max = 128, message = "foodBrand must be at most 128 characters")
	String foodBrand,
	String foodItemType,
	String foodCategory,
	@Size(max = 64, message = "foodSubcategory must be at most 64 characters")
	String foodSubcategory,
	@Size(max = 64, message = "foodBarcode must be at most 64 characters")
	String foodBarcode,
	String sourceType,
	boolean isPublic,
	@Min(value = 1, message = "rating must be between 1 and 5")
	@Max(value = 5, message = "rating must be between 1 and 5")
	int rating,
	String verdict,
	List<String> quickTags,
	@Size(max = 500, message = "comment must be at most 500 characters")
	String comment,
	@DecimalMin(value = "0.0", message = "price must be non-negative")
	BigDecimal price,
	@Size(max = 255, message = "location must be at most 255 characters")
	String location,
	OffsetDateTime recordTime,
	List<@Valid CreateFoodRecordImageRequest> images
) {

	public List<CreateFoodRecordImageRequest> imagesOrEmpty() {
		return images == null ? List.of() : images;
	}

	public List<String> quickTagsOrEmpty() {
		return quickTags == null ? List.of() : quickTags;
	}
}
