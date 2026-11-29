package com.snk.server.domain.record;

import com.snk.server.domain.user.AnonymousDevice;
import com.snk.server.domain.food.CreateManualFoodItemCommand;
import com.snk.server.domain.food.FoodSearchItem;
import com.snk.server.domain.food.ManualFoodItemService;
import com.snk.server.infrastructure.persistence.food.FoodItemEntity;
import com.snk.server.infrastructure.persistence.food.FoodItemRepository;
import com.snk.server.infrastructure.persistence.record.FoodRecordCommentEntity;
import com.snk.server.infrastructure.persistence.record.FoodRecordCommentRepository;
import com.snk.server.infrastructure.persistence.record.FoodRecordEntity;
import com.snk.server.infrastructure.persistence.record.FoodRecordImageEntity;
import com.snk.server.infrastructure.persistence.record.FoodRecordImageRepository;
import com.snk.server.infrastructure.persistence.record.FoodRecordRepository;
import com.snk.server.infrastructure.persistence.user.UserEntity;
import com.snk.server.infrastructure.persistence.user.UserRepository;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FoodRecordService {

	private static final Set<String> ALLOWED_VERDICTS = Set.of("repurchase", "neutral", "avoid", "wishlist");
	private static final int MAX_QUICK_TAGS = 10;
	private static final int MAX_QUICK_TAG_LENGTH = 20;

	private final FoodRecordRepository foodRecordRepository;
	private final FoodRecordImageRepository foodRecordImageRepository;
	private final FoodRecordCommentRepository foodRecordCommentRepository;
	private final UserRepository userRepository;
	private final FoodItemRepository foodItemRepository;
	private final ManualFoodItemService manualFoodItemService;

	public FoodRecordService(
		FoodRecordRepository foodRecordRepository,
		FoodRecordImageRepository foodRecordImageRepository,
		FoodRecordCommentRepository foodRecordCommentRepository,
		UserRepository userRepository,
		FoodItemRepository foodItemRepository,
		ManualFoodItemService manualFoodItemService
	) {
		this.foodRecordRepository = foodRecordRepository;
		this.foodRecordImageRepository = foodRecordImageRepository;
		this.foodRecordCommentRepository = foodRecordCommentRepository;
		this.userRepository = userRepository;
		this.foodItemRepository = foodItemRepository;
		this.manualFoodItemService = manualFoodItemService;
	}

	@Transactional
	public FoodRecordResult createRecord(FoodRecordCreateCommand command) {
		UserEntity user = userRepository.findById(command.userId())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));
		FoodItemEntity foodItem = foodItemRepository.findById(command.foodItemId())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food item not found."));

		List<FoodRecordImageValue> images = normalizeImages(command.images());
		FoodRecordEntity savedRecord = saveRecordEntity(
			user,
			foodItem,
			command.sourceType(),
			command.isPublic(),
			command.rating(),
			command.verdict(),
			command.quickTags(),
			command.comment(),
			command.price(),
			command.location(),
			command.recordTime(),
			images
		);
		return toResult(savedRecord, images);
	}

	@Transactional
	public FoodRecordHistoryItem quickCreateRecord(QuickRecordCreateCommand command) {
		UserEntity user = userRepository.findById(command.userId())
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

		List<FoodRecordImageValue> images = normalizeImages(command.images());
		String coverThumb = preferredCoverUrl(images);
		FoodItemEntity foodItem;
		String sourceType;

		if (command.foodItemId() != null) {
			foodItem = foodItemRepository.findById(command.foodItemId())
				.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food item not found."));
			sourceType = normalizeQuickSourceType(command.sourceType(), "text_search");
		} else {
			String foodName = normalizeOptionalText(command.foodName());
			if (foodName == null) {
				throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "foodName is required when foodItemId is absent.");
			}
			String itemType = normalizeOptionalText(command.foodItemType());
			if (itemType == null) {
				itemType = "packaged_product";
			}
			String category = normalizeOptionalText(command.foodCategory());
			if (category == null) {
				category = "snack";
			}
			String normalizedBarcode = normalizeOptionalText(command.foodBarcode());
			FoodItemEntity existingByBarcode = (normalizedBarcode != null && "packaged_product".equals(itemType))
				? foodItemRepository.findFirstByItemTypeAndBarcode("packaged_product", normalizedBarcode).orElse(null)
				: null;
			if (existingByBarcode != null) {
				foodItem = existingByBarcode;
				sourceType = "text_search";
			} else {
				FoodSearchItem createdItem = manualFoodItemService.createPendingItem(
					new CreateManualFoodItemCommand(
						command.userId(),
						foodName,
						itemType,
						category,
						command.foodSubcategory(),
						command.foodBrand(),
						normalizedBarcode,
						coverThumb
					)
				);
				foodItem = foodItemRepository.findById(createdItem.id())
					.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food item not found."));
				sourceType = "manual";
			}
		}

		FoodRecordEntity savedRecord = saveRecordEntity(
			user,
			foodItem,
			sourceType,
			command.isPublic(),
			command.rating(),
			command.verdict(),
			command.quickTags(),
			command.comment(),
			command.price(),
			command.location(),
			command.recordTime(),
			images
		);
		return toHistoryItem(savedRecord, images, 0, null);
	}

	private FoodRecordEntity saveRecordEntity(
		UserEntity user,
		FoodItemEntity foodItem,
		String sourceType,
		boolean isPublic,
		short rating,
		String rawVerdict,
		List<String> rawQuickTags,
		String comment,
		BigDecimal price,
		String location,
		OffsetDateTime recordTime,
		List<FoodRecordImageValue> images
	) {
		OffsetDateTime now = OffsetDateTime.now();
		FoodRecordEntity entity = new FoodRecordEntity();
		entity.setUser(user);
		entity.setFoodItem(foodItem);
		entity.setSourceType(sourceType);
		entity.setPublic(isPublic);
		entity.setRating(rating);
		entity.setVerdict(resolveVerdict(rawVerdict, rating));
		entity.setQuickTags(encodeQuickTags(rawQuickTags));
		entity.setComment(normalizeOptionalText(comment));
		entity.setPrice(price);
		entity.setLocation(normalizeOptionalText(location));
		entity.setRecordTime(recordTime != null ? recordTime : now);
		entity.setUpdatedAt(now);

		FoodRecordEntity savedRecord = foodRecordRepository.save(entity);
		if (!images.isEmpty()) {
			foodRecordImageRepository.saveAll(toImageEntities(savedRecord, images));
			if (foodItem.getCoverImageUrl() == null || foodItem.getCoverImageUrl().isBlank()) {
				foodItem.setCoverImageUrl(preferredCoverUrl(images));
				foodItemRepository.save(foodItem);
			}
		}
		return savedRecord;
	}

	@Transactional
	public FoodRecordResult likeRecord(Long recordId) {
		FoodRecordEntity entity = foodRecordRepository.findById(recordId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food record not found."));
		entity.setLikeCount(entity.getLikeCount() + 1);
		entity.setUpdatedAt(OffsetDateTime.now());
		return toResult(foodRecordRepository.save(entity));
	}

	@Transactional(readOnly = true)
	public FoodRecordResult getRecordForUser(Long recordId, Long userId) {
		return toResult(requireOwnedRecord(recordId, userId));
	}

	@Transactional
	public FoodRecordResult updateRecord(FoodRecordUpdateCommand command) {
		FoodRecordEntity entity = requireOwnedRecord(command.recordId(), command.userId());
		entity.setRating(command.rating());
		entity.setVerdict(resolveVerdict(command.verdict(), command.rating()));
		if (command.quickTags() != null) {
			entity.setQuickTags(encodeQuickTags(command.quickTags()));
		}
		entity.setComment(normalizeOptionalText(command.comment()));
		entity.setPublic(command.isPublic());
		if (command.price() != null || command.location() != null) {
			entity.setPrice(command.price());
			entity.setLocation(normalizeOptionalText(command.location()));
		}
		entity.setUpdatedAt(OffsetDateTime.now());
		FoodRecordEntity savedRecord = foodRecordRepository.save(entity);
		foodRecordImageRepository.deleteByRecord_Id(savedRecord.getId());
		List<FoodRecordImageValue> images = normalizeImages(command.images());
		if (!images.isEmpty()) {
			foodRecordImageRepository.saveAll(toImageEntities(savedRecord, images));
		}
		return toResult(savedRecord, images);
	}

	@Transactional
	public int mergeUserFoodRecords(Long userId, String authorization, Long sourceFoodItemId, Long targetFoodItemId) {
		AnonymousDevice.requireOwner(userRepository, userId, authorization);
		if (sourceFoodItemId.equals(targetFoodItemId)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "sourceFoodItemId and targetFoodItemId must differ.");
		}
		FoodItemEntity source = foodItemRepository.getReferenceById(sourceFoodItemId);
		FoodItemEntity target = foodItemRepository.findVisibleMergeTarget(targetFoodItemId, userId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Target food item not found."));
		return foodRecordRepository.reassignUserRecordsFoodItem(userId, source, target, OffsetDateTime.now());
	}

	@Transactional
	public FoodRecordResult deleteRecord(Long recordId, Long userId) {
		FoodRecordEntity entity = requireOwnedRecord(recordId, userId);
		OffsetDateTime now = OffsetDateTime.now();
		entity.setDeletedAt(now);
		entity.setUpdatedAt(now);
		return toResult(foodRecordRepository.save(entity));
	}

	@Transactional
	public FoodRecordCommentResult createComment(Long recordId, Long userId, String content) {
		FoodRecordEntity record = requirePublicRecord(recordId);
		UserEntity user = userRepository.findById(userId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "User not found."));

		FoodRecordCommentEntity entity = new FoodRecordCommentEntity();
		entity.setRecord(record);
		entity.setUser(user);
		entity.setContent(content.trim());

		return toCommentResult(foodRecordCommentRepository.save(entity));
	}

	@Transactional(readOnly = true)
	public List<FoodRecordCommentResult> listComments(Long recordId, int limit) {
		requirePublicRecord(recordId);
		int normalizedLimit = Math.min(Math.max(limit, 1), 20);
		return foodRecordCommentRepository.findByRecord_IdOrderByCreatedAtDesc(
				recordId,
				PageRequest.of(0, normalizedLimit)
			).stream()
			.map(this::toCommentResult)
			.toList();
	}

	@Transactional(readOnly = true)
	public List<FoodRecordHistoryItem> listRecentRecords(Long userId, int page, int limit) {
		int normalizedLimit = Math.min(Math.max(limit, 1), 40);
		List<FoodRecordEntity> records = foodRecordRepository.findByUser_IdAndDeletedAtIsNullOrderByRecordTimeDesc(
			userId,
			PageRequest.of(page, normalizedLimit)
		);
		Map<Long, List<FoodRecordImageValue>> imagesByRecordId = imagesByRecordId(
			records.stream()
				.map(FoodRecordEntity::getId)
				.toList()
		);
		return records.stream()
			.map(entity -> toHistoryItem(entity, imagesByRecordId.getOrDefault(entity.getId(), List.of()), 0, null))
			.toList();
	}

	@Transactional(readOnly = true)
	public FoodRecordSyncResult syncRecords(Long userId, OffsetDateTime since, int limit) {
		int normalizedLimit = Math.min(Math.max(limit, 1), 500);
		OffsetDateTime serverTime = OffsetDateTime.now();
		if (since == null) {
			List<FoodRecordEntity> records = foodRecordRepository.findByUser_IdAndDeletedAtIsNullOrderByRecordTimeDesc(
				userId,
				PageRequest.of(0, normalizedLimit)
			);
			Map<Long, List<FoodRecordImageValue>> imagesByRecordId = imagesByRecordId(
				records.stream().map(FoodRecordEntity::getId).toList()
			);
			List<FoodRecordHistoryItem> items = records.stream()
				.map(entity -> toHistoryItem(entity, imagesByRecordId.getOrDefault(entity.getId(), List.of()), 0, null))
				.toList();
			return new FoodRecordSyncResult(items, List.of(), serverTime, records.size() >= normalizedLimit);
		}

		List<FoodRecordEntity> changed = foodRecordRepository.findByUser_IdAndUpdatedAtAfterOrderByUpdatedAtAsc(
			userId,
			since,
			PageRequest.of(0, normalizedLimit)
		);
		List<FoodRecordEntity> active = new ArrayList<>();
		List<Long> deletedIds = new ArrayList<>();
		for (FoodRecordEntity entity : changed) {
			if (entity.getDeletedAt() != null) {
				deletedIds.add(entity.getId());
			} else {
				active.add(entity);
			}
		}
		Map<Long, List<FoodRecordImageValue>> imagesByRecordId = imagesByRecordId(
			active.stream().map(FoodRecordEntity::getId).toList()
		);
		List<FoodRecordHistoryItem> items = active.stream()
			.map(entity -> toHistoryItem(entity, imagesByRecordId.getOrDefault(entity.getId(), List.of()), 0, null))
			.toList();
		return new FoodRecordSyncResult(items, deletedIds, serverTime, changed.size() >= normalizedLimit);
	}

	@Transactional(readOnly = true)
	public List<FoodRecordHistoryItem> listPublicRecords(int limit) {
		int normalizedLimit = Math.min(Math.max(limit, 1), 20);
		List<FoodRecordEntity> records = foodRecordRepository.findByIsPublicTrueAndDeletedAtIsNullOrderByRecordTimeDesc(
			PageRequest.of(0, normalizedLimit)
		);
		List<Long> recordIds = records.stream().map(FoodRecordEntity::getId).toList();
		Map<Long, List<FoodRecordImageValue>> imagesByRecordId = imagesByRecordId(recordIds);
		Map<Long, CommentSummary> commentSummaryByRecordId = commentSummaryByRecordId(recordIds);
		return records.stream()
			.map(entity -> {
				CommentSummary summary = commentSummaryByRecordId.getOrDefault(entity.getId(), CommentSummary.EMPTY);
				return toHistoryItem(
					entity,
					imagesByRecordId.getOrDefault(entity.getId(), List.of()),
					summary.count(),
					summary.latestComment()
				);
			})
			.toList();
	}

	private Map<Long, CommentSummary> commentSummaryByRecordId(Collection<Long> recordIds) {
		if (recordIds.isEmpty()) {
			return Map.of();
		}
		List<FoodRecordCommentEntity> comments = foodRecordCommentRepository.findByRecord_IdInOrderByCreatedAtDesc(recordIds);
		if (comments == null || comments.isEmpty()) {
			return Map.of();
		}
		Map<Long, Integer> counts = new LinkedHashMap<>();
		Map<Long, String> latest = new LinkedHashMap<>();
		for (FoodRecordCommentEntity comment : comments) {
			Long recordId = comment.getRecord().getId();
			counts.merge(recordId, 1, Integer::sum);
			latest.putIfAbsent(recordId, comment.getContent());
		}
		Map<Long, CommentSummary> result = new LinkedHashMap<>();
		counts.forEach((recordId, count) -> result.put(recordId, new CommentSummary(count, latest.get(recordId))));
		return result;
	}

	private record CommentSummary(int count, String latestComment) {
		static final CommentSummary EMPTY = new CommentSummary(0, null);
	}

	private FoodRecordResult toResult(FoodRecordEntity entity) {
		return toResult(entity, imagesForRecord(entity.getId()));
	}

	private FoodRecordResult toResult(FoodRecordEntity entity, List<FoodRecordImageValue> images) {
		return new FoodRecordResult(
			entity.getId(),
			entity.getUser().getId(),
			entity.getFoodItem().getId(),
			entity.getSourceType(),
			entity.isPublic(),
			entity.getRating(),
			resolveVerdict(entity.getVerdict(), entity.getRating()),
			decodeQuickTags(entity.getQuickTags()),
			entity.getComment(),
			entity.getPrice(),
			entity.getLocation(),
			entity.getLikeCount(),
			entity.getRecordTime(),
			entity.getCreatedAt(),
			entity.getUpdatedAt() != null ? entity.getUpdatedAt() : entity.getCreatedAt(),
			images
		);
	}

	private FoodRecordCommentResult toCommentResult(FoodRecordCommentEntity entity) {
		return new FoodRecordCommentResult(
			entity.getId(),
			entity.getRecord().getId(),
			entity.getUser().getId(),
			entity.getContent(),
			entity.getCreatedAt()
		);
	}

	private FoodRecordEntity requirePublicRecord(Long recordId) {
		FoodRecordEntity record = foodRecordRepository.findById(recordId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food record not found."));
		if (record.getDeletedAt() != null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Food record not found.");
		}
		if (!record.isPublic()) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Private record comments are not available.");
		}
		return record;
	}

	private FoodRecordEntity requireOwnedRecord(Long recordId, Long userId) {
		FoodRecordEntity record = foodRecordRepository.findById(recordId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food record not found."));
		if (record.getDeletedAt() != null) {
			throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Food record not found.");
		}
		if (!record.getUser().getId().equals(userId)) {
			throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Food record does not belong to this user.");
		}
		return record;
	}

	private FoodRecordHistoryItem toHistoryItem(
		FoodRecordEntity entity,
		List<FoodRecordImageValue> images,
		int commentCount,
		String latestComment
	) {
		return new FoodRecordHistoryItem(
			entity.getId(),
			entity.getUser().getId(),
			entity.getFoodItem().getId(),
			entity.getFoodItem().getName(),
			entity.getFoodItem().getItemType(),
			entity.getFoodItem().getCategory(),
			entity.getFoodItem().getSubcategory(),
			entity.getFoodItem().getBrand(),
			entity.getFoodItem().getBarcode(),
			entity.getFoodItem().getCoverImageUrl(),
			entity.getSourceType(),
			entity.isPublic(),
			entity.getRating(),
			resolveVerdict(entity.getVerdict(), entity.getRating()),
			decodeQuickTags(entity.getQuickTags()),
			entity.getComment(),
			entity.getPrice(),
			entity.getLocation(),
			entity.getLikeCount(),
			commentCount,
			latestComment,
			entity.getRecordTime(),
			entity.getCreatedAt(),
			entity.getUpdatedAt() != null ? entity.getUpdatedAt() : entity.getCreatedAt(),
			images
		);
	}

	private List<FoodRecordImageEntity> toImageEntities(
		FoodRecordEntity record,
		List<FoodRecordImageValue> images
	) {
		return images.stream()
			.map(image -> {
				FoodRecordImageEntity entity = new FoodRecordImageEntity();
				entity.setRecord(record);
				entity.setImageUrl(image.imageUrl());
				entity.setThumbnailUrl(image.thumbnailUrl());
				return entity;
			})
			.toList();
	}

	private Map<Long, List<FoodRecordImageValue>> imagesByRecordId(Collection<Long> recordIds) {
		if (recordIds.isEmpty()) {
			return Map.of();
		}
		List<FoodRecordImageEntity> entities = foodRecordImageRepository.findByRecord_IdInOrderByCreatedAtAsc(recordIds);
		if (entities == null) {
			return Map.of();
		}
		return entities.stream()
			.collect(
				Collectors.groupingBy(
					entity -> entity.getRecord().getId(),
					Collectors.mapping(this::toImageValue, Collectors.toList())
				)
			);
	}

	private List<FoodRecordImageValue> imagesForRecord(Long recordId) {
		return imagesByRecordId(List.of(recordId)).getOrDefault(recordId, List.of());
	}

	private List<FoodRecordImageValue> normalizeImages(List<FoodRecordImageValue> images) {
		if (images == null) {
			return List.of();
		}
		return images.stream()
			.filter(image -> image.imageUrl() != null && !image.imageUrl().isBlank())
			.toList();
	}

	private String preferredCoverUrl(List<FoodRecordImageValue> images) {
		if (images == null || images.isEmpty()) {
			return null;
		}
		FoodRecordImageValue first = images.getFirst();
		if (first.thumbnailUrl() != null && !first.thumbnailUrl().isBlank()) {
			return first.thumbnailUrl();
		}
		return first.imageUrl();
	}

	private FoodRecordImageValue toImageValue(FoodRecordImageEntity entity) {
		return new FoodRecordImageValue(entity.getImageUrl(), entity.getThumbnailUrl());
	}

	private String resolveVerdict(String rawVerdict, short rating) {
		if (rawVerdict == null || rawVerdict.isBlank()) {
			return rating >= 4 ? "repurchase" : (rating <= 2 ? "avoid" : "neutral");
		}
		String normalized = rawVerdict.trim().toLowerCase(Locale.ROOT);
		if (!ALLOWED_VERDICTS.contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "verdict must be repurchase, neutral, or avoid.");
		}
		return normalized;
	}

	private String encodeQuickTags(List<String> tags) {
		if (tags == null || tags.isEmpty()) {
			return "";
		}
		LinkedHashSet<String> normalized = new LinkedHashSet<>();
		for (String tag : tags) {
			if (tag == null) {
				continue;
			}
			String cleaned = tag.replace(",", " ").replace("\n", " ").replace("\r", " ").trim();
			if (cleaned.isBlank()) {
				continue;
			}
			if (cleaned.length() > MAX_QUICK_TAG_LENGTH) {
				cleaned = cleaned.substring(0, MAX_QUICK_TAG_LENGTH);
			}
			normalized.add(cleaned);
			if (normalized.size() >= MAX_QUICK_TAGS) {
				break;
			}
		}
		return String.join(",", normalized);
	}

	private List<String> decodeQuickTags(String raw) {
		if (raw == null || raw.isBlank()) {
			return List.of();
		}
		return Arrays.stream(raw.split(","))
			.map(String::trim)
			.filter(tag -> !tag.isBlank())
			.toList();
	}

	private String normalizeOptionalText(String value) {
		if (value == null) {
			return null;
		}
		String trimmed = value.trim();
		return trimmed.isBlank() ? null : trimmed;
	}

	private String normalizeQuickSourceType(String rawSourceType, String defaultValue) {
		String normalized = normalizeOptionalText(rawSourceType);
		if (normalized == null) {
			return defaultValue;
		}
		if (!Set.of("text_search", "manual").contains(normalized)) {
			throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid record source type.");
		}
		return normalized;
	}
}
