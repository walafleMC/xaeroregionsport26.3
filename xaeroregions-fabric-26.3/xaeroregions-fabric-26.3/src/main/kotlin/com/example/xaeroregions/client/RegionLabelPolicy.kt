package com.example.xaeroregions.client

/** Keeps a fixed-size map label from overwhelming its zoomed-out region. */
internal object RegionLabelPolicy {
    private const val HORIZONTAL_MARGIN = 12
    private const val VERTICAL_MARGIN = 8

    fun shouldRender(
        enabled: Boolean,
        projectedRegionWidth: Int,
        projectedRegionHeight: Int,
        labelWidth: Int,
        labelHeight: Int,
    ): Boolean = enabled &&
        projectedRegionWidth >= labelWidth + HORIZONTAL_MARGIN &&
        projectedRegionHeight >= labelHeight + VERTICAL_MARGIN
}
