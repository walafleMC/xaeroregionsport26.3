package com.example.xaeroregions.common.region

object RegionCategory {
    val PREDEFINED: List<String> = listOf("Town", "Dungeon", "Resource", "Farm")
    fun normalize(value: String?): String? = value?.trim().orEmpty().ifEmpty { null }
}
