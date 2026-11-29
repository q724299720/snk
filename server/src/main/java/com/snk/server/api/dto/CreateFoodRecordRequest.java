package com.snk.server.api.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public record CreateFoodRecordRequest(
	@NotNull(message = "userId is required")
	Long userId,
	@NotNull(message = "foodItemId is required")
	Long foodItemId,
	@NotBlank(message = "sourceType is required")
	String sourceType,
	boolean isPublic,
	@Min(value = 1, message = "rating must be between 1 and 5")
	@Max(value = 5, message = "rating must be between 1 and 5")
	int rating,
	@Size(max = 500, message = "comment must be at most 500 characters")
	String comment,
	OffsetDateTime recordTime,
	List<@Valid CreateFoodRecordImageRequest> images,
	String verdict,
	List<String> quickTags,
	@DecimalMin(value = "0.0", message = "price must be non-negative")
	BigDecimal price,
	@Size(max = 255, message = "location must be at most 255 characters")
	String location
) {

	public List<CreateFoodRecordImageRequest> imagesOrEmpty() {
		return images == null ? List.of() : images;
	}

	public List<String> quickTagsOrEmpty() {
		return quickTags == null ? List.of() : quickTags;
	}
}
