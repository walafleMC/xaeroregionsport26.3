package com.example.xaeroregions.client

import net.minecraft.client.Minecraft

object ClientDimensionMatcher {
    fun normalize(raw: String?): String {
        val value = raw?.trim().orEmpty()
        if (value.isBlank() || value == "placeholder") {
            return currentLevelDimension() ?: "minecraft:overworld"
        }
        if (':' in value) return value
        return when (value) {
            "overworld" -> "minecraft:overworld"
            "the_nether" -> "minecraft:the_nether"
            "the_end" -> "minecraft:the_end"
            else -> value
        }
    }

    fun matches(stored: String, current: String): Boolean = normalizeStored(stored) == normalize(current)

    fun currentLevelDimension(): String? = Minecraft.getInstance().level?.dimension()?.identifier()?.toString()

    private fun normalizeStored(raw: String): String =
        if (raw == "placeholder") "minecraft:overworld" else normalize(raw)
}
