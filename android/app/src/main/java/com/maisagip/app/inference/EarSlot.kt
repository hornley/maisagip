package com.maisagip.app.inference

import kotlin.math.abs

data class EarSlot(val number: Int, val box: Box, val finding: EarFinding? = null)

object ReadingOrder {
    fun <T> sort(items: List<T>, boxOf: (T) -> Box): List<T> {
        if (items.size < 2) return items
        val byCenterY = items.sortedBy { centerY(boxOf(it)) }
        val heights = items.map { boxOf(it).y1 - boxOf(it).y0 }.sorted()
        val rowGap = heights[heights.size / 2] * 0.5f
        val rows = mutableListOf<MutableList<T>>()
        var lastCenter = Float.NEGATIVE_INFINITY
        byCenterY.forEach { item ->
            val center = centerY(boxOf(item))
            if (rows.isEmpty() || abs(center - lastCenter) > rowGap) rows += mutableListOf<T>()
            rows.last() += item
            lastCenter = center
        }
        return rows.flatMap { row -> row.sortedBy { boxOf(it).x0 } }
    }

    private fun centerY(box: Box) = (box.y0 + box.y1) / 2f
}
