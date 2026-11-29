package com.snk.server.api.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record MergeUserFoodRecordsRequest(
	@NotNull(message = "userId is required")
	@Positive(message = "userId must be positive")
	Long userId,
	@NotNull(message = "sourceFoodItemId is required")
	@Positive(message = "sourceFoodItemId must be positive")
	Long sourceFoodItemId,
	@NotNull(message = "targetFoodItemId is required")
	@Positive(message = "targetFoodItemId must be positive")
	Long targetFoodItemId
) {
}
