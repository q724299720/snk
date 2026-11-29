package com.snk.server.domain.food;

import com.snk.server.domain.user.AnonymousDevice;
import com.snk.server.infrastructure.persistence.user.UserRepository;
import org.springframework.transaction.annotation.Transactional;
import com.snk.server.infrastructure.persistence.food.FoodItemEntity;
import com.snk.server.infrastructure.persistence.food.FoodItemRepository;
import com.snk.server.infrastructure.persistence.food.FoodSearchProjection;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class FoodSearchService {

	private final FoodItemRepository foodItemRepository;

	private final UserRepository userRepository;

	public FoodSearchService(FoodItemRepository foodItemRepository, UserRepository userRepository) {
		this.userRepository = userRepository;
		this.foodItemRepository = foodItemRepository;
	}

	public FoodSearchResult search(String rawQuery) {
		String query = rawQuery == null ? "" : rawQuery.trim();
		return searchWithQueryVariants(query, foodItemRepository::searchApproved);
	}

	public FoodSearchResult search(String rawQuery, Long userId) {
		if (userId == null || userId <= 0L) {
			return search(rawQuery);
		}
		String query = rawQuery == null ? "" : rawQuery.trim();
		return searchWithQueryVariants(query, searchQuery -> foodItemRepository.searchVisibleToUser(searchQuery, userId));
	}

	public Optional<FoodSearchItem> lookupByBarcode(String rawBarcode) {
		return findBarcode(rawBarcode, null);
	}

	@Transactional
	public Optional<FoodSearchItem> lookupByBarcode(String rawBarcode, Long userId, String authorization) {
		AnonymousDevice.requireOwner(userRepository, userId, authorization);
		return findBarcode(rawBarcode, userId);
	}

	private Optional<FoodSearchItem> findBarcode(String rawBarcode, Long userId) {
		String barcode = rawBarcode == null ? "" : rawBarcode.trim();
		if (barcode.isBlank()) {
			return Optional.empty();
		}
		Optional<FoodItemEntity> approved = foodItemRepository.findByAuditStatusAndBarcode("approved", barcode);
		if (approved.isPresent()) {
			return approved.map(this::toItem);
		}
		if (userId != null && userId > 0L) {
			return foodItemRepository.findFirstByItemTypeAndBarcode("packaged_product", barcode)
				.filter(item -> "pending".equals(item.getAuditStatus())
					&& item.getCreatedByUser() != null
					&& userId.equals(item.getCreatedByUser().getId()))
				.map(this::toItem);
		}
		return Optional.empty();
	}

	public FoodSearchResult recommendRelatedFoods(Long foodItemId, int limit) {
		int normalizedLimit = Math.min(Math.max(limit, 1), 10);
		FoodItemEntity seed = foodItemRepository.findById(foodItemId)
			.orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Food item not found."));

		LinkedHashMap<Long, FoodSearchItem> items = new LinkedHashMap<>();
		for (String query : buildRecommendationQueries(seed)) {
			for (FoodSearchProjection candidate : foodItemRepository.searchApproved(query)) {
				if (candidate.getId().equals(seed.getId())) {
					continue;
				}
				items.putIfAbsent(candidate.getId(), toItem(candidate));
				if (items.size() >= normalizedLimit) {
					return new FoodSearchResult(new ArrayList<>(items.values()), "related");
				}
			}
		}

		return new FoodSearchResult(new ArrayList<>(items.values()), items.isEmpty() ? "weak" : "related");
	}

	private FoodSearchItem toItem(FoodSearchProjection projection) {
		return new FoodSearchItem(
			projection.getId(),
			projection.getName(),
			projection.getItemType(),
			projection.getCategory(),
			projection.getSubcategory(),
			projection.getBrand(),
			projection.getBarcode(),
			projection.getCoverImageUrl(),
			projection.getAverageRating(),
			projection.getAuditStatus()
		);
	}

	private FoodSearchItem toItem(FoodItemEntity entity) {
		return new FoodSearchItem(
			entity.getId(),
			entity.getName(),
			entity.getItemType(),
			entity.getCategory(),
			entity.getSubcategory(),
			entity.getBrand(),
			entity.getBarcode(),
			entity.getCoverImageUrl(),
			null,
			entity.getAuditStatus()
		);
	}

	private FoodSearchResult searchWithQueryVariants(
		String query,
		Function<String, List<FoodSearchProjection>> searcher
	) {
		LinkedHashMap<Long, FoodSearchItem> items = new LinkedHashMap<>();
		String matchedQuery = query;
		for (String searchQuery : buildSearchQueries(query)) {
			List<FoodSearchProjection> projections = searcher.apply(searchQuery);
			if (projections == null || projections.isEmpty()) {
				continue;
			}
			matchedQuery = searchQuery;
			for (FoodSearchProjection projection : projections) {
				items.putIfAbsent(projection.getId(), toItem(projection));
			}
			if ("strong".equals(resolveQualitySignal(searchQuery, new ArrayList<>(items.values())))) {
				break;
			}
		}
		List<FoodSearchItem> resultItems = new ArrayList<>(items.values());
		return new FoodSearchResult(resultItems, resolveQualitySignal(matchedQuery, resultItems));
	}

	private String resolveQualitySignal(String query, List<FoodSearchItem> items) {
		if (items.isEmpty()) {
			return "weak";
		}
		FoodSearchItem top = items.getFirst();
		String normalizedQuery = query.toLowerCase();
		String normalizedName = top.name().toLowerCase();
		if (normalizedName.equals(normalizedQuery) || normalizedName.startsWith(normalizedQuery)) {
			return "strong";
		}
		return "weak";
	}

	private List<String> buildSearchQueries(String query) {
		Set<String> queries = new LinkedHashSet<>();
		addQuery(queries, query);
		String compacted = query.replaceAll("\\s+", "");
		addQuery(queries, compacted);
		return new ArrayList<>(queries);
	}

	private List<String> buildRecommendationQueries(FoodItemEntity entity) {
		Set<String> queries = new LinkedHashSet<>();
		addQuery(queries, entity.getBrand());
		addQuery(queries, entity.getSubcategory());
		addQuery(queries, entity.getCategory());
		addQuery(queries, entity.getName());
		return new ArrayList<>(queries);
	}

	private void addQuery(Set<String> queries, String value) {
		String normalized = value == null ? null : value.trim();
		if (normalized != null && !normalized.isBlank()) {
			queries.add(normalized);
		}
	}
}
