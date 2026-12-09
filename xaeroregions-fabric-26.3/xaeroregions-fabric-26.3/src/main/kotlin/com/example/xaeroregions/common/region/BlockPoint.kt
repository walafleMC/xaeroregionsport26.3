package com.example.xaeroregions.common.region

import kotlin.math.floor

data class BlockPoint(val x: Int, val z: Int) {
    fun chunkX(): Int = floorDiv16(x)
    fun chunkZ(): Int = floorDiv16(z)

    companion object {
        fun floorDiv16(value: Int): Int = floor(value / 16.0).toInt()
    }
}
