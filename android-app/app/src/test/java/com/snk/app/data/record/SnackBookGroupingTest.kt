package com.snk.app.data.record

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnackBookGroupingTest {

    private fun sampleRecord(
        id: Long,
        foodItemId: Long,
        foodName: String,
        brand: String? = "乐事",
        category: String = "snack",
        rating: Int = 5,
        verdict: String = deriveVerdictFromRating(rating),
        comment: String? = null,
        quickTags: List<String> = emptyList(),
        price: Double? = null,
        location: String? = null,
        recordTime: String = "2026-11-20T10:00:00Z",
    ) = FoodRecordHistoryItem(
        id = id,
        userId = 100L,
        foodItemId = foodItemId,
        foodName = foodName,
        foodItemType = "packaged_product",
        foodCategory = category,
        foodSubcategory = "chips",
        foodBrand = brand,
        foodCoverImageUrl = null,
        sourceType = "text_search",
        isPublic = false,
        rating = rating,
        comment = comment,
        likeCount = 0,
        recordTime = recordTime,
        createdAt = recordTime,
        images = emptyList(),
        verdict = verdict,
        quickTags = quickTags,
        price = price,
        location = location,
    )

    @Test
    fun `groupRecordsBySnack aggregates multiple purchases of same snack`() {
        val records = listOf(
            sampleRecord(
                id = 2,
                foodItemId = 10,
                foodName = "乐事黄瓜味薯片",
                rating = 5,
                verdict = VERDICT_REPURCHASE,
                comment = "冰箱冰一下更脆",
                quickTags = listOf("酥脆", "不腻"),
                price = 5.9,
                location = "盒马",
                recordTime = "2026-11-20T10:00:00Z",
            ),
            sampleRecord(
                id = 1,
                foodItemId = 10,
                foodName = "乐事黄瓜味薯片",
                rating = 4,
                verdict = VERDICT_REPURCHASE,
                comment = "清爽解馋",
                quickTags = listOf("不腻"),
                price = 6.5,
                recordTime = "2026-09-04T10:00:00Z",
            ),
            sampleRecord(
                id = 3,
                foodItemId = 20,
                foodName = "乐事咸蛋黄味薯片",
                rating = 2,
                verdict = VERDICT_AVOID,
                comment = "偏腥别再买",
                recordTime = "2026-10-01T10:00:00Z",
            ),
        )

        val groups = groupRecordsBySnack(records)

        assertEquals(2, groups.size)
        val cucumber = groups[0]
        assertEquals(10L, cucumber.foodItemId)
        assertEquals(2, cucumber.purchaseCount)
        assertEquals(4.5, cucumber.averageRating, 0.01)
        assertEquals(VERDICT_REPURCHASE, cucumber.latestVerdict)
        assertEquals("冰箱冰一下更脆", cucumber.latestComment)
        assertEquals(5.9, cucumber.commonPrice!!, 0.01)
        assertEquals(listOf("酥脆", "不腻"), cucumber.topTags)
    }

    @Test
    fun `filterSnackGroups matches name brand comment tags and verdict instantaneously`() {
        val groups = groupRecordsBySnack(
            listOf(
                sampleRecord(
                    id = 1,
                    foodItemId = 10,
                    foodName = "乐事黄瓜味薯片",
                    brand = "乐事",
                    rating = 5,
                    verdict = VERDICT_REPURCHASE,
                    comment = "冰镇超爽",
                    quickTags = listOf("酥脆"),
                    location = "盒马",
                ),
                sampleRecord(
                    id = 2,
                    foodItemId = 20,
                    foodName = "三只松鼠夏威夷果",
                    brand = "三只松鼠",
                    rating = 2,
                    verdict = VERDICT_AVOID,
                    comment = "有几颗发苦",
                ),
            ),
        )

        // Match by review text + store name
        val byReview = filterSnackGroups(groups, query = "冰镇 盒马")
        assertEquals(1, byReview.size)
        assertEquals(10L, byReview.first().foodItemId)

        // Filter by avoid verdict
        val avoidOnly = filterSnackGroups(groups, query = "", verdictFilter = VERDICT_AVOID)
        assertEquals(1, avoidOnly.size)
        assertEquals(20L, avoidOnly.first().foodItemId)

        // Multi-token match by brand + quick tag
        val byBrandAndTag = filterSnackGroups(groups, query = "乐事 酥脆")
        assertTrue(byBrandAndTag.any { it.foodItemId == 10L })
    }
}
