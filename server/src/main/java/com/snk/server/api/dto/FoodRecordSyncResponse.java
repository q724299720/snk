package com.snk.server.api.dto;

import com.snk.server.domain.record.FoodRecordSyncResult;
import java.time.OffsetDateTime;
import java.util.List;

public record FoodRecordSyncResponse(
	List<FoodRecordHistoryResponse> records,
	List<Long> deletedIds,
	OffsetDateTime serverTime,
	boolean hasMore
) {

	public static FoodRecordSyncResponse from(FoodRecordSyncResult result) {
		return new FoodRecordSyncResponse(
			result.records().stream()
				.map(FoodRecordHistoryResponse::from)
				.toList(),
			result.deletedIds(),
			result.serverTime(),
			result.hasMore()
		);
	}
}
