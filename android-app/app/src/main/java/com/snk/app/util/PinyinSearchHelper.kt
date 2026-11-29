package com.snk.app.util

import java.nio.charset.Charset
import java.util.Locale

/**
 * Lightweight, 100% offline Chinese Pinyin first-letter (initial) helper using standard GB2312 code boundaries.
 * Maps e.g. "香蕉牛奶" -> "xjnn", "乐事黄瓜味薯片" -> "lshgwsp", preserving ASCII letters and digits.
 */
object PinyinSearchHelper {
    private val gbkCharset: Charset = Charset.forName("GBK")

    private val gb2312Boundaries = intArrayOf(
        1601, 1637, 1833, 2078, 2274, 2302, 2433, 2594, 2787,
        3106, 3212, 3472, 3635, 3722, 3730, 3858, 4027, 4086,
        4390, 4558, 4684, 4925, 5249, 5590,
    )

    private val initialLetters = charArrayOf(
        'a', 'b', 'c', 'd', 'e', 'f', 'g', 'h', 'j',
        'k', 'l', 'm', 'n', 'o', 'p', 'q', 'r', 's',
        't', 'w', 'x', 'y', 'z',
    )

    // Common snack characters outside GB2312 Level-1 sequential ordering
    private val overrides = mapOf(
        '薯' to 's', '柠' to 'n', '檬' to 'm', '莓' to 'm', '酪' to 'l',
        '抹' to 'm', '烤' to 'k', '辣' to 'l', '咸' to 'x', '甜' to 't',
        '酥' to 's', '脆' to 'c', '糯' to 'n', '芋' to 'y', '柚' to 'y',
        '椰' to 'y', '芝' to 'z', '咖' to 'k', '啡' to 'f', '蚝' to 'h',
        '鱿' to 'y', '卤' to 'l', '鸭' to 'y', '脖' to 'b', '爪' to 'z',
        '咪' to 'm', '旺' to 'w', '啵' to 'b', '芙' to 'f', '蓉' to 'r',
        '酥' to 's', '饼' to 'b', '楂' to 'z', '枣' to 'z', '栗' to 'l',
        '榛' to 'z', '杏' to 'x', '核' to 'h', '腰' to 'y', '碧' to 'b',
        '葡' to 'p', '萄' to 't', '荔' to 'l', '榴' to 'l', '莲' to 'l',
        '芒' to 'm', '猕' to 'm', '桃' to 't', '樱' to 'y', '橘' to 'j',
        '橙' to 'c', '啤' to 'p', '汽' to 'q', '苏' to 's', '乌' to 'w',
        '茉' to 'm', '莉' to 'l', '桂' to 'g', '玫' to 'm', '瑰' to 'g',
        '椒' to 'j', '蒜' to 's', '葱' to 'c', '姜' to 'j', '孜' to 'z',
        '烤' to 'k', '熏' to 'x', '焗' to 'j', '炖' to 'd', '拌' to 'b',
    )

    fun toInitials(input: String): String {
        if (input.isBlank()) return ""
        val sb = StringBuilder(input.length)
        for (ch in input) {
            when {
                ch.isLetterOrDigit() && ch.code < 128 -> sb.append(ch.lowercaseChar())
                ch.isWhitespace() -> sb.append(' ')
                else -> {
                    val initial = charToInitial(ch)
                    if (initial != null) {
                        sb.append(initial)
                    }
                }
            }
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    fun toCompactInitials(input: String): String =
        toInitials(input).replace(" ", "")

    private fun charToInitial(ch: Char): Char? {
        overrides[ch]?.let { return it }
        val bytes = ch.toString().toByteArray(gbkCharset)
        if (bytes.size != 2) return null
        val high = (bytes[0].toInt() and 0xFF) - 160
        val low = (bytes[1].toInt() and 0xFF) - 160
        if (high < 16 || high > 55 || low < 1 || low > 94) return null
        val code = high * 100 + low
        for (i in 0 until initialLetters.size) {
            if (code >= gb2312Boundaries[i] && code < gb2312Boundaries[i + 1]) {
                return initialLetters[i]
            }
        }
        return null
    }

    fun matchesQuery(textBlob: String, initialsBlob: String, rawQuery: String): Boolean {
        val normalized = rawQuery.trim().lowercase(Locale.ROOT)
        if (normalized.isBlank()) return true
        val tokens = normalized.split(Regex("\\s+")).filter(String::isNotBlank)
        return tokens.all { token ->
            textBlob.contains(token) || initialsBlob.contains(token)
        }
    }
}
