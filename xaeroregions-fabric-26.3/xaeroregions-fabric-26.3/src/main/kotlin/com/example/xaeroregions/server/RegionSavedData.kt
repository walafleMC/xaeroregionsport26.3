package com.example.xaeroregions.server

import com.example.xaeroregions.XaeroRegionsMod
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionPointMarker
import com.example.xaeroregions.common.region.RegionPointMode
import java.util.UUID
import com.example.xaeroregions.Compat.compoundAt
import com.example.xaeroregions.Compat.listOrEmpty
import com.example.xaeroregions.Compat.putUuid
import com.example.xaeroregions.Compat.stringOr
import com.example.xaeroregions.Compat.uuidOrNull
import net.minecraft.nbt.CompoundTag
import net.minecraft.util.datafix.DataFixTypes
import net.minecraft.nbt.ListTag
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.saveddata.SavedData
import net.minecraft.world.level.saveddata.SavedDataType

class RegionSavedData : SavedData() {
    private val regions = LinkedHashMap<UUID, Region>()
    private val points = LinkedHashMap<UUID, RegionPointMarker>()
    private val hiddenRegionsByPlayer = LinkedHashMap<UUID, LinkedHashSet<UUID>>()
    private val customIconNames = LinkedHashMap<UUID, String>()

    fun allRegions(): List<Region> = regions.values.toList()
    fun region(id: UUID): Region? = regions[id]
    fun allRegionsVisibleTo(playerId: UUID): List<Region> = regions.values.filterNot { isRegionHiddenFor(playerId, it.id) }
    fun hiddenRegionIdsFor(playerId: UUID): Set<UUID> = hiddenRegionsByPlayer[playerId]?.toSet() ?: emptySet()
    fun isRegionHiddenFor(playerId: UUID, regionId: UUID): Boolean = hiddenRegionsByPlayer[playerId]?.contains(regionId) == true
    fun allPointsFor(owner: UUID): List<RegionPointMarker> = points.values.filter { it.owner == owner }
    fun allCustomIconIds(): List<UUID> = customIconNames.keys.toList()
    fun customIconName(id: UUID): String? = customIconNames[id]

    fun upsert(region: Region) {
        regions[region.id] = region
        region.icon.customIdOrNull()?.let { customIconNames.putIfAbsent(it, "custom-$it.png") }
        setDirty()
    }

    fun delete(id: UUID): Boolean {
        val removed = regions.remove(id) != null
        if (removed) {
            hiddenRegionsByPlayer.values.forEach { it.remove(id) }
            hiddenRegionsByPlayer.entries.removeIf { it.value.isEmpty() }
            setDirty()
        }
        return removed
    }

    fun hideRegionFor(playerId: UUID, regionId: UUID): Boolean {
        if (!regions.containsKey(regionId)) return false
        val changed = hiddenRegionsByPlayer.getOrPut(playerId) { LinkedHashSet() }.add(regionId)
        if (changed) setDirty()
        return changed
    }

    fun showRegionFor(playerId: UUID, regionId: UUID): Boolean {
        val hidden = hiddenRegionsByPlayer[playerId] ?: return false
        val changed = hidden.remove(regionId)
        if (hidden.isEmpty()) hiddenRegionsByPlayer.remove(playerId)
        if (changed) setDirty()
        return changed
    }

    fun upsertPoint(point: RegionPointMarker) {
        points[point.id] = point.sanitized()
        setDirty()
    }

    fun deletePoint(id: UUID): RegionPointMarker? = points.remove(id)?.also { setDirty() }

    fun deletePointsAt(owner: UUID, dimension: String, x: Int, y: Int, z: Int): List<RegionPointMarker> {
        val removed = points.values.filter { it.owner == owner && it.dimension == dimension && it.x == x && it.y == y && it.z == z }
        if (removed.isNotEmpty()) {
            removed.forEach { points.remove(it.id) }
            setDirty()
        }
        return removed
    }

    fun consumeWaitEnterPoints(owner: UUID, dimension: String, chunkX: Int, chunkZ: Int): List<RegionPointMarker> {
        val removed = points.values.filter {
            it.owner == owner && it.dimension == dimension && it.mode == RegionPointMode.WAIT_ENTER &&
                it.chunkX() == chunkX && it.chunkZ() == chunkZ
        }
        if (removed.isNotEmpty()) {
            removed.forEach { points.remove(it.id) }
            setDirty()
        }
        return removed
    }

    fun rememberIcon(id: UUID, name: String) {
        customIconNames[id] = name.take(96)
        setDirty()
    }

    /** Serialises to the same CompoundTag layout the 1.21.1 version wrote, so old worlds keep their regions. */
    fun toTag(): CompoundTag {
        val tag = CompoundTag()
        tag.put("regions", ListTag().apply { regions.values.forEach { add(RegionNbt.write(it)) } })
        tag.put("points", ListTag().apply { points.values.forEach { add(RegionPointNbt.write(it)) } })
        tag.put("hiddenRegions", ListTag().apply {
            hiddenRegionsByPlayer.forEach { (player, hidden) ->
                if (hidden.isNotEmpty()) add(CompoundTag().apply {
                    putUuid("player", player)
                    put("regions", ListTag().apply {
                        hidden.forEach { id -> add(CompoundTag().apply { putUuid("id", id) }) }
                    })
                })
            }
        })
        tag.put("icons", ListTag().apply {
            customIconNames.forEach { (id, name) -> add(CompoundTag().apply { putUuid("id", id); putString("name", name) }) }
        })
        return tag
    }

    companion object {
        /**
         * PORT-CHECK: SavedData is codec-based since 1.21.5 (SavedDataType). The id uses the default namespace on
         * purpose: it maps to `data/xaeroregions.dat`, the file the 1.21.1 version used, so existing worlds migrate.
         * The last argument (DataFixTypes) is required in 26.x; SAVED_DATA_COMMAND_STORAGE is a placeholder
         * for "free-form mod data". PORT-CHECK: confirm the constant name and that its fixers leave custom keys alone.
         */
        private val TYPE: SavedDataType<RegionSavedData> = SavedDataType(
            Identifier.withDefaultNamespace("xaeroregions"),
            { RegionSavedData() },
            CompoundTag.CODEC.xmap({ load(it) }, { it.toTag() }),
            DataFixTypes.SAVED_DATA_COMMAND_STORAGE,
        )

        fun get(server: MinecraftServer): RegionSavedData = server.overworld().dataStorage.computeIfAbsent(TYPE)

        fun load(tag: CompoundTag): RegionSavedData {
            val data = RegionSavedData()
            val regionTags = tag.listOrEmpty("regions")
            for (i in 0 until regionTags.size) RegionNbt.read(regionTags.compoundAt(i))?.let { data.regions[it.id] = it }
            val pointTags = tag.listOrEmpty("points")
            for (i in 0 until pointTags.size) RegionPointNbt.read(pointTags.compoundAt(i))?.let { data.points[it.id] = it }
            val hiddenTags = tag.listOrEmpty("hiddenRegions")
            for (i in 0 until hiddenTags.size) {
                val playerTag = hiddenTags.compoundAt(i)
                val player = playerTag.uuidOrNull("player") ?: continue
                val ids = LinkedHashSet<UUID>()
                val idTags = playerTag.listOrEmpty("regions")
                for (j in 0 until idTags.size) {
                    idTags.compoundAt(j).uuidOrNull("id")?.takeIf(data.regions::containsKey)?.let(ids::add)
                }
                if (ids.isNotEmpty()) data.hiddenRegionsByPlayer[player] = ids
            }
            val iconTags = tag.listOrEmpty("icons")
            for (i in 0 until iconTags.size) {
                val icon = iconTags.compoundAt(i)
                icon.uuidOrNull("id")?.let { data.customIconNames[it] = icon.stringOr("name") }
            }
            val hiddenCount = data.hiddenRegionsByPlayer.values.sumOf { it.size }
            XaeroRegionsMod.LOGGER.info(
                "Loaded ${data.regions.size} Xaero regions, ${data.points.size} point markers, $hiddenCount hidden region entries and ${data.customIconNames.size} custom icons."
            )
            return data
        }
    }
}
