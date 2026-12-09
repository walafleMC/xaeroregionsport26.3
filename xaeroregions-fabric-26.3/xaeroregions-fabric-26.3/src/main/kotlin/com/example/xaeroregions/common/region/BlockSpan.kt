package com.example.xaeroregions.common.region

data class BlockSpan(val z: Int, val startX: Int, val endX: Int) {
    init {
        require(startX <= endX) { "startX must be <= endX" }
    }
}
