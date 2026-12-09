package com.example.xaeroregions.common.region

data class ChunkKey(val dimension: String, val x: Int, val z: Int) {
    fun packedXZ(): Long = pack(x, z)

    companion object {
        fun pack(x: Int, z: Int): Long = (z.toLong() shl 32) or (x.toLong() and 0xffffffffL)
        fun unpackX(key: Long): Int = key.toInt()
        fun unpackZ(key: Long): Int = (key ushr 32).toInt()
    }
}
