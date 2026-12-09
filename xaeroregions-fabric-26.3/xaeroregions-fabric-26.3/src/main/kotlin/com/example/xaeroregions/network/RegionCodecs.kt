package com.example.xaeroregions.network

import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.common.region.PredefinedPointIcons
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import com.example.xaeroregions.common.region.RegionPointMarker
import com.example.xaeroregions.common.region.RegionPointMode
import java.util.UUID
import net.minecraft.network.FriendlyByteBuf

object RegionCodecs {
    const val MAX_REGIONS_PER_SYNC = 10_000
    const val MAX_POINTS_PER_SYNC = 10_000
    const val MAX_VERTICES = 4_096

    fun writeRegion(buf: FriendlyByteBuf, region: Region) {
        buf.writeUUID(region.id)
        buf.writeUtf(region.dimension)
        buf.writeVarInt(region.vertices.size)
        region.vertices.forEach { buf.writeInt(it.x); buf.writeInt(it.z) }
        buf.writeInt(region.argb)
        buf.writeFloat(region.opacity)
        buf.writeUtf(region.name, 64)
        buf.writeBoolean(region.category != null)
        region.category?.let { buf.writeUtf(it, 48) }
        buf.writeEnum(region.icon.kind)
        buf.writeUtf(region.icon.id, 64)
        buf.writeBoolean(region.anchor != null)
        region.anchor?.let { buf.writeInt(it.x); buf.writeInt(it.z) }
        buf.writeLong(region.createdAt)
        buf.writeLong(region.updatedAt)
        writeNullableUuid(buf, region.createdBy)
        writeNullableUuid(buf, region.updatedBy)
    }

    fun readRegion(buf: FriendlyByteBuf): Region {
        val id = buf.readUUID()
        val dimension = buf.readUtf(256)
        val count = buf.readVarInt().coerceIn(0, MAX_VERTICES)
        val vertices = ArrayList<BlockPoint>(count)
        repeat(count) { vertices += BlockPoint(buf.readInt(), buf.readInt()) }
        val argb = buf.readInt()
        val opacity = buf.readFloat().coerceIn(0.0f, 1.0f)
        val name = buf.readUtf(64)
        val category = if (buf.readBoolean()) buf.readUtf(48) else null
        val iconKind = buf.readEnum(RegionIconKind::class.java)
        val iconId = buf.readUtf(64)
        val anchor = if (buf.readBoolean()) BlockPoint(buf.readInt(), buf.readInt()) else null
        val createdAt = buf.readLong()
        val updatedAt = buf.readLong()
        return Region(
            id, dimension, vertices, argb, opacity, name, category,
            RegionIconRef(iconKind, iconId.ifBlank { RegionIconRef.DEFAULT_ID }), anchor,
            createdAt, updatedAt, readNullableUuid(buf), readNullableUuid(buf)
        )
    }

    fun writePoint(buf: FriendlyByteBuf, point: RegionPointMarker) {
        buf.writeUUID(point.id)
        buf.writeUUID(point.owner)
        buf.writeUtf(point.ownerName, 32)
        buf.writeUtf(point.dimension, 256)
        buf.writeInt(point.x); buf.writeInt(point.y); buf.writeInt(point.z)
        buf.writeEnum(point.mode)
        buf.writeUtf(point.iconId, 64)
        buf.writeUtf(point.label, 80)
        buf.writeLong(point.createdAt)
        writeNullableUuid(buf, point.createdBy)
    }

    fun readPoint(buf: FriendlyByteBuf): RegionPointMarker = RegionPointMarker(
        id = buf.readUUID(), owner = buf.readUUID(), ownerName = buf.readUtf(32), dimension = buf.readUtf(256),
        x = buf.readInt(), y = buf.readInt(), z = buf.readInt(), mode = buf.readEnum(RegionPointMode::class.java),
        iconId = PredefinedPointIcons.normalize(buf.readUtf(64)) ?: PredefinedPointIcons.DEFAULT,
        label = buf.readUtf(80), createdAt = buf.readLong(), createdBy = readNullableUuid(buf)
    ).sanitized()

    fun writeUuidList(buf: FriendlyByteBuf, values: List<UUID>) {
        buf.writeVarInt(values.size)
        values.forEach(buf::writeUUID)
    }

    fun readUuidList(buf: FriendlyByteBuf): List<UUID> {
        val count = buf.readVarInt().coerceIn(0, MAX_REGIONS_PER_SYNC)
        return List(count) { buf.readUUID() }
    }

    fun writeIconBytes(buf: FriendlyByteBuf, bytes: ByteArray) {
        require(bytes.size <= 65_536) { "Icon packet exceeds maximum size." }
        buf.writeByteArray(bytes)
    }

    fun readIconBytes(buf: FriendlyByteBuf): ByteArray = buf.readByteArray(65_536)

    private fun writeNullableUuid(buf: FriendlyByteBuf, value: UUID?) {
        buf.writeBoolean(value != null)
        value?.let(buf::writeUUID)
    }

    private fun readNullableUuid(buf: FriendlyByteBuf): UUID? = if (buf.readBoolean()) buf.readUUID() else null
}
