package com.example.xaeroregions.client

data class PixelIcon(val width: Int, val height: Int, val pixels: IntArray) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is PixelIcon && width == other.width && height == other.height && pixels.contentEquals(other.pixels))

    override fun hashCode(): Int = 31 * (31 * width.hashCode() + height.hashCode()) + pixels.contentHashCode()
    override fun toString(): String = "PixelIcon(width=$width, height=$height, pixels=${pixels.contentToString()})"
}
