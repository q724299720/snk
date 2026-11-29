package com.snk.app.data.record

import com.snk.app.util.PinyinSearchHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
        foodBarcode: String? = null,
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
        foodBarcode = foodBarcode,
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

    @Test
    fun `pinyin initials search matches Chinese snack names offline`() {
        assertEquals("xjnn", PinyinSearchHelper.toCompactInitials("香蕉牛奶"))
        assertEquals("lshgwsp", PinyinSearchHelper.toCompactInitials("乐事黄瓜味薯片"))

        val groups = groupRecordsBySnack(
            listOf(
                sampleRecord(id = 1, foodItemId = 10, foodName = "香蕉牛奶", brand = "宾格瑞"),
                sampleRecord(id = 2, foodItemId = 20, foodName = "乐事黄瓜味薯片", brand = "乐事"),
            ),
        )

        val hitByInitials = filterSnackGroups(groups, query = "xjnn")
        assertEquals(1, hitByInitials.size)
        assertEquals(10L, hitByInitials.first().foodItemId)

        val hitByBrandAndInitials = filterSnackGroups(groups, query = "ls hgw")
        assertEquals(1, hitByBrandAndInitials.size)
        assertEquals(20L, hitByBrandAndInitials.first().foodItemId)
    }

    @Test
    fun `sort options order snacks by rating and purchase count`() {
        val groups = groupRecordsBySnack(
            listOf(
                sampleRecord(id = 1, foodItemId = 1, foodName = "最近一般零食", rating = 3, verdict = VERDICT_NEUTRAL),
                sampleRecord(id = 2, foodItemId = 2, foodName = "常买零食", rating = 4, verdict = VERDICT_REPURCHASE),
                sampleRecord(id = 3, foodItemId = 2, foodName = "常买零食", rating = 4, verdict = VERDICT_REPURCHASE),
                sampleRecord(id = 4, foodItemId = 2, foodName = "常买零食", rating = 4, verdict = VERDICT_REPURCHASE),
                sampleRecord(id = 5, foodItemId = 3, foodName = "满分零食", rating = 5, verdict = VERDICT_REPURCHASE),
                sampleRecord(id = 6, foodItemId = 4, foodName = "想买零食", rating = 3, verdict = VERDICT_WISHLIST),
            ),
        )

        val byRating = filterSnackGroups(groups, query = "", sortOption = SnackSortOption.HIGHEST_RATING)
        assertEquals(3L, byRating.first().foodItemId)
        assertEquals(4L, byRating.last().foodItemId) // wishlist-only goes last

        val byCount = filterSnackGroups(groups, query = "", sortOption = SnackSortOption.MOST_BOUGHT)
        assertEquals(2L, byCount.first().foodItemId)
        assertEquals(3, byCount.first().purchaseCount)
    }

    @Test
    fun `price history stats compute minPrice location avgPrice and priceCount`() {
        val groups = groupRecordsBySnack(
            listOf(
                sampleRecord(id = 3, foodItemId = 10, foodName = "乐事原味", price = 7.5, location = "全家"),
                sampleRecord(id = 2, foodItemId = 10, foodName = "乐事原味", price = 4.9, location = "拼多多"),
                sampleRecord(id = 1, foodItemId = 10, foodName = "乐事原味", price = null, location = null),
            ),
        )
        val group = groups.single()
        assertEquals(2, group.priceCount)
        assertEquals(4.9, group.minPrice!!, 0.01)
        assertEquals("拼多多", group.minPriceLocation)
        assertEquals(6.2, group.avgPrice!!, 0.01)
    }

    @Test
    fun `duplicate snack finder barcode lookup wishlist and markdown export work`() {
        val groups = groupRecordsBySnack(
            listOf(
                sampleRecord(
                    id = 1,
                    foodItemId = 10,
                    foodName = "香蕉牛奶",
                    brand = "宾格瑞",
                    rating = 5,
                    verdict = VERDICT_REPURCHASE,
                    price = 6.5,
                    location = "罗森",
                    foodBarcode = "6901234567890",
                    comment = "好喝",
                ),
                sampleRecord(
                    id = 2,
                    foodItemId = 20,
                    foodName = "抹茶生巧",
                    brand = "Royz",
                    rating = 3,
                    verdict = VERDICT_WISHLIST,
                    comment = "朋友安利",
                ),
            ),
        )

        // Duplicate detection
        val similar = findSimilarBoughtSnacks(groups, "香蕉牛奶 200ml")
        assertEquals(1, similar.size)
        assertEquals(10L, similar.first().foodItemId)
        assertTrue(findSimilarBoughtSnacks(groups, "a").isEmpty())

        // Barcode lookup
        val byBarcode = findLocalSnackByBarcode(groups, "6901234567890")
        assertNotNull(byBarcode)
        assertEquals(10L, byBarcode!!.foodItemId)
        assertNull(findLocalSnackByBarcode(groups, "999999999"))

        // Wishlist filter & isWishlistOnly
        val wishlistOnly = filterSnackGroups(groups, query = "", verdictFilter = VERDICT_WISHLIST)
        assertEquals(1, wishlistOnly.size)
        assertTrue(wishlistOnly.first().isWishlistOnly)
        assertFalse(groups.first().isWishlistOnly)

        // Markdown export
        val md = exportSnacksAsMarkdown(groups)
        assertTrue(md.contains("# 我的 SNK 零食本清单"))
        assertTrue(md.contains("香蕉牛奶"))
        assertTrue(md.contains("最低价：¥6.5（罗森）"))
        assertTrue(md.contains("抹茶生巧 [想买 · 待尝"))
    }
}
