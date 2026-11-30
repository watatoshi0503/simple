package com.example.simple.ui.app

import java.util.Locale
import kotlin.math.floor

private val FLOAT_PREFIX = Regex("^\\s*[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?")

/** JavaScript の parseFloat と同じ「先頭から読める数値」を返す。読めなければ null。 */
internal fun parseFloatPrefix(text: String): Double? =
    FLOAT_PREFIX.find(text)?.value?.trim()?.toDoubleOrNull()

/**
 * 1部品の値段（購入金額 ÷ 購入部品数）。
 * 割り切れるときは整数、そうでなければ小数第1位まで。計算できないときは空文字。
 */
internal fun calcUnitPrice(price: String, count: String): String {
    val priceValue = parseFloatPrefix(price)
    val countValue = parseFloatPrefix(count)
    if (priceValue == null || countValue == null || countValue <= 0.0) return ""

    val unit = priceValue / countValue
    if (unit.isNaN() || unit.isInfinite()) return ""

    return if (unit == floor(unit)) {
        unit.toLong().toString()
    } else {
        String.format(Locale.US, "%.1f", unit)
    }
}
