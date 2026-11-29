package com.snk.server.api.dto;

public record MergeUserFoodRecordsResponse(
	int migratedRecordCount,
	Long targetFoodItemId
) {
}
