package com.example.xaeroregions.common.region

import java.util.UUID

enum class RegionIconKind { PREDEFINED, CUSTOM }

data class RegionIconRef(
    val kind: RegionIconKind = RegionIconKind.PREDEFINED,
    val id: String = DEFAULT_ID
) {
    fun customIdOrNull(): UUID? = if (kind == RegionIconKind.CUSTOM) runCatching { UUID.fromString(id) }.getOrNull() else null

    companion object {
        const val DEFAULT_ID = "pin"
        val DEFAULT = RegionIconRef()
    }
}
