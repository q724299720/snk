package com.snk.server.api.controller;

import com.snk.server.api.dto.CreateFoodRecordCommentRequest;
import com.snk.server.api.dto.CreateFoodRecordRequest;
import com.snk.server.api.dto.FoodRecordCommentResponse;
import com.snk.server.api.dto.FoodRecordHistoryResponse;
import com.snk.server.api.dto.FoodRecordImageResponse;
import com.snk.server.api.dto.FoodRecordResponse;
import com.snk.server.api.dto.FoodRecordSyncResponse;
import com.snk.server.api.dto.MergeUserFoodRecordsRequest;
import com.snk.server.api.dto.MergeUserFoodRecordsResponse;
import com.snk.server.api.dto.QuickCreateFoodRecordRequest;
import com.snk.server.api.dto.UpdateFoodRecordRequest;
import com.snk.server.domain.record.FoodRecordCreateCommand;
import com.snk.server.domain.record.FoodRecordHistoryItem;
import com.snk.server.domain.record.FoodRecordImageValue;
import com.snk.server.domain.record.FoodRecordResult;
import com.snk.server.domain.record.FoodRecordService;
import com.snk.server.domain.record.FoodRecordUpdateCommand;
import com.snk.server.domain.record.QuickRecordCreateCommand;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Set;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/records")
@Validated
public class FoodRecordController {

	private static final Set<String> ALLOWED_SOURCE_TYPES = Set.of("text_search", "manual");

	private final FoodRecordService foodRecordService;

	public FoodRecordController(FoodRecordService foodRecordService) {
		this.foodRecordService = foodRecordService;
	}

	@GetMapping
	public List<FoodRecordHistoryResponse> listRecentRecords(
		@RequestParam("userId") @Positive Long userId,
		@RequestParam(value = "page", defaultValue = "0") @PositiveOrZero int page,
		@RequestParam(value = "limit", defaultValue = "20") @Positive int limit
	) {
		return foodRecordService.listRecentRecords(userId, page, limit).stream()
			.map(FoodRecordHistoryResponse::from)
			.toList();
	}

	@GetMapping("/sync")
	public FoodRecordSyncResponse syncRecords(
		@RequestParam("userId") @Positive Long userId,
		@RequestParam(value = "since", required = false)
		@DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) OffsetDateTime since,
		@RequestParam(value = "limit", defaultValue = "200") @Positive int limit
	) {
		return FoodRecordSyncResponse.from(foodRecordService.syncRecords(userId, since, limit));
	}

	@GetMapping("/public")
	public List<FoodRecordHistoryResponse> listPublicRecords(
		@RequestParam(value = "limit", defaultValue = "10") @Positive int limit
	) {
		return foodRecordService.listPublicRecords(limit).stream()
			.map(FoodRecordHistoryResponse::from)
			.toList();
	}

	@GetMapping("/{recordId}")
	public FoodRecordResponse getRecord(
		@PathVariable @Positive Long recordId,
		@RequestParam("userId") @Positive Long userId
	) {
		return toResponse(foodRecordService.getRecordForUser(recordId, userId));
	}

	@PostMapping
	@ResponseStatus(HttpStatus.CREATED)
	public FoodRecordResponse createRecord(@Valid @RequestBody CreateFoodRecordRequest request) {
		FoodRecordResult result = foodRecordService.createRecord(
			new FoodRecordCreateCommand(
				request.userId(),
				request.foodItemId(),
				validateSourceType(request.sourceType()),
				request.isPublic(),
				(short) request.rating(),
				request.comment(),
				request.recordTime(),
				request.imagesOrEmpty().stream()
					.map(image -> new FoodRecordImageValue(image.imageUrl(), image.thumbnailUrl()))
					.toList(),
				request.verdict(),
				request.quickTagsOrEmpty(),
				request.price(),
				request.location()
			)
		);
		return toResponse(result);
	}

	@PostMapping("/quick")
	@ResponseStatus(HttpStatus.CREATED)
	public FoodRecordHistoryResponse quickCreateRecord(@Valid @RequestBody QuickCreateFoodRecordRequest request) {
		FoodRecordHistoryItem item = foodRecordService.quickCreateRecord(
			new QuickRecordCreateCommand(
				request.userId(),
				request.foodItemId(),
				request.foodName(),
				request.foodBrand(),
				request.foodItemType(),
				request.foodCategory(),
				request.foodSubcategory(),
				request.foodBarcode(),
				request.sourceType(),
				request.isPublic(),
				(short) request.rating(),
				request.verdict(),
				request.quickTagsOrEmpty(),
				request.comment(),
				request.price(),
				request.location(),
				request.recordTime(),
				request.imagesOrEmpty().stream()
					.map(image -> new FoodRecordImageValue(image.imageUrl(), image.thumbnailUrl()))
					.toList()
			)
		);
		return FoodRecordHistoryResponse.from(item);
	}

	@PutMapping("/{recordId}")
	public FoodRecordResponse updateRecord(
		@PathVariable @Positive Long recordId,
		@Valid @RequestBody UpdateFoodRecordRequest request
	) {
		return toResponse(
			foodRecordService.updateRecord(
				new FoodRecordUpdateCommand(
					recordId,
					request.userId(),
					(short) request.rating(),
					request.comment(),
					request.isPublic(),
					request.imagesOrEmpty().stream()
						.map(image -> new FoodRecordImageValue(image.imageUrl(), image.thumbnailUrl()))
						.toList(),
					request.verdict(),
					request.quickTags(),
					request.price(),
					request.location()
				)
			)
		);
	}

	@PostMapping("/merge-food")
	public MergeUserFoodRecordsResponse mergeUserFoodRecords(
		@Valid @RequestBody MergeUserFoodRecordsRequest request,
		@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization
	) {
		int migrated = foodRecordService.mergeUserFoodRecords(
			request.userId(), authorization,
			request.sourceFoodItemId(),
			request.targetFoodItemId()
		);
		return new MergeUserFoodRecordsResponse(migrated, request.targetFoodItemId());
	}

	@DeleteMapping("/{recordId}")
	@ResponseStatus(HttpStatus.NO_CONTENT)
	public void deleteRecord(
		@PathVariable @Positive Long recordId,
		@RequestParam("userId") @Positive Long userId
	) {
		foodRecordService.deleteRecord(recordId, userId);
	}

	private String validateSourceType(String sourceType) {
		String normalizedSourceType = sourceType.trim();
		if (!ALLOWED_SOURCE_TYPES.contains(normalizedSourceType)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid record source type.");
		}
		return normalizedSourceType;
	}

	@PostMapping("/{recordId}/like")
	@ResponseStatus(HttpStatus.OK)
	public FoodRecordResponse likeRecord(@PathVariable @Positive Long recordId) {
		FoodRecordResult result = foodRecordService.likeRecord(recordId);
		return toResponse(result);
	}

	@GetMapping("/{recordId}/comments")
	public List<FoodRecordCommentResponse> listComments(
		@PathVariable @Positive Long recordId,
		@RequestParam(value = "limit", defaultValue = "10") @Positive int limit
	) {
		return foodRecordService.listComments(recordId, limit).stream()
			.map(FoodRecordCommentResponse::from)
			.toList();
	}

	@PostMapping("/{recordId}/comments")
	@ResponseStatus(HttpStatus.CREATED)
	public FoodRecordCommentResponse createComment(
		@PathVariable @Positive Long recordId,
		@Valid @RequestBody CreateFoodRecordCommentRequest request
	) {
		return FoodRecordCommentResponse.from(
			foodRecordService.createComment(recordId, request.userId(), request.content())
		);
	}

	private FoodRecordResponse toResponse(FoodRecordResult result) {
		return new FoodRecordResponse(
			result.id(),
			result.userId(),
			result.foodItemId(),
			result.sourceType(),
			result.isPublic(),
			result.rating(),
			result.verdict(),
			result.quickTags(),
			result.comment(),
			result.price(),
			result.location(),
			result.likeCount(),
			result.recordTime(),
			result.createdAt(),
			result.updatedAt(),
			result.images().stream()
				.map(FoodRecordImageResponse::from)
				.toList()
		);
	}
}
