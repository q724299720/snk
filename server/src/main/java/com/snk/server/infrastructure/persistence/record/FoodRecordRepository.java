package com.snk.server.infrastructure.persistence.record;

import com.snk.server.infrastructure.persistence.food.FoodItemEntity;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface FoodRecordRepository extends JpaRepository<FoodRecordEntity, Long> {

	@EntityGraph(attributePaths = {"foodItem"})
	List<FoodRecordEntity> findByUser_IdAndDeletedAtIsNullOrderByRecordTimeDesc(Long userId, Pageable pageable);

	@EntityGraph(attributePaths = {"foodItem"})
	List<FoodRecordEntity> findByIsPublicTrueAndDeletedAtIsNullOrderByRecordTimeDesc(Pageable pageable);

	@EntityGraph(attributePaths = {"foodItem"})
	List<FoodRecordEntity> findByUser_IdAndUpdatedAtAfterOrderByUpdatedAtAsc(
		Long userId,
		OffsetDateTime updatedAfter,
		Pageable pageable
	);

	@Modifying
	@Query("UPDATE FoodRecordEntity record SET record.foodItem = :targetFoodItem WHERE record.foodItem = :sourceFoodItem")
	int reassignFoodItem(FoodItemEntity sourceFoodItem, FoodItemEntity targetFoodItem);

	@Modifying
	@Query("UPDATE FoodRecordEntity record SET record.foodItem = :targetFoodItem, record.updatedAt = :updatedAt WHERE record.user.id = :userId AND record.foodItem = :sourceFoodItem AND record.deletedAt IS NULL")
	int reassignUserRecordsFoodItem(
		Long userId,
		FoodItemEntity sourceFoodItem,
		FoodItemEntity targetFoodItem,
		OffsetDateTime updatedAt
	);
}
