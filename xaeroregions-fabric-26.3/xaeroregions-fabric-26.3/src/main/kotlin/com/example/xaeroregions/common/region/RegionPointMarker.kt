package com.example.xaeroregions.common.region

import java.util.Locale
import java.util.UUID

enum class RegionPointMode {
    WAIT_ENTER,
    WAIT_COMMAND;

    val id: String get() = name.lowercase(Locale.ROOT).replace("_", "")

    companion object {
        val SUGGESTIONS: List<String> = entries.map { it.id }
        fun parse(input: String): RegionPointMode? = entries.firstOrNull {
            it.id.equals(input, true) || it.name.equals(input, true)
        }
    }
}

object PredefinedPointIcons {
    const val DEFAULT = "point"
    val IDS: List<String> = listOf(
        DEFAULT, "pin", "town", "dungeon", "resource", "farm", "home", "mine",
        "cave", "portal", "danger", "shop", "castle", "tree", "water", "quest"
    )

    fun normalize(input: String): String? {
        val id = input.trim().lowercase(Locale.ROOT)
        return when {
            id == "daungeon" -> "dungeon"
            id in IDS -> id
            else -> null
        }
    }
}

data class RegionPointMarker(
    val id: UUID,
    val owner: UUID,
    val ownerName: String,
    val dimension: String,
    val x: Int,
    val y: Int,
    val z: Int,
    val mode: RegionPointMode,
    val iconId: String,
    val label: String,
    val createdAt: Long,
    val createdBy: UUID?
) {
    fun blockPoint() = BlockPoint(x, z)
    fun chunkX(): Int = BlockPoint.floorDiv16(x)
    fun chunkZ(): Int = BlockPoint.floorDiv16(z)
    fun displayLabel(): String = label.ifBlank { "Point" }

    fun sanitized(): RegionPointMarker = copy(
        ownerName = ownerName.take(MAX_OWNER_NAME_LENGTH),
        iconId = PredefinedPointIcons.normalize(iconId) ?: PredefinedPointIcons.DEFAULT,
        label = label.trim().ifBlank { "Point" }.take(MAX_LABEL_LENGTH)
    )

    companion object {
        const val MAX_OWNER_NAME_LENGTH = 32
        const val MAX_LABEL_LENGTH = 80
    }
}
