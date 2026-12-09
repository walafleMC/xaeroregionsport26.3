package com.example.xaeroregions.client

internal class MarkerCollisionIndex(
    private val enabled: Boolean,
    private val cellSize: Int = 32,
) {
    private val occupiedByCell = HashMap<Long, MutableList<MarkerRect>>()

    fun claim(rect: MarkerRect): Boolean {
        if (!enabled) return true
        val cells = cellsFor(rect)
        if (cells.any { key -> occupiedByCell[key]?.any(rect::intersects) == true }) return false
        cells.forEach { key -> occupiedByCell.getOrPut(key) { arrayListOf() }.add(rect) }
        return true
    }

    private fun cellsFor(rect: MarkerRect): List<Long> {
        val keys = ArrayList<Long>(4)
        for (cellY in Math.floorDiv(rect.top, cellSize)..Math.floorDiv(rect.bottom, cellSize)) {
            for (cellX in Math.floorDiv(rect.left, cellSize)..Math.floorDiv(rect.right, cellSize)) {
                keys += cellX.toLong() shl 32 xor (cellY.toLong() and 0xFFFFFFFFL)
            }
        }
        return keys
    }
}

internal data class MarkerRect(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    fun intersects(other: MarkerRect): Boolean =
        left <= other.right && right >= other.left && top <= other.bottom && bottom >= other.top
}
