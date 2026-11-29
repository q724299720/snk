package com.snk.server.domain.record;

import java.time.OffsetDateTime;
import java.util.List;

public record FoodRecordSyncResult(
	List<FoodRecordHistoryItem> records,
	List<Long> deletedIds,
	OffsetDateTime serverTime,
	boolean hasMore
) {
}
