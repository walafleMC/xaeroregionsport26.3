@file:Suppress("UNCHECKED_CAST")

package com.example.xaeroregions.network

import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionPointMarker
import java.util.Arrays
import java.util.UUID
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.codec.StreamCodec
import net.minecraft.network.protocol.common.custom.CustomPacketPayload
import net.minecraft.resources.Identifier

private fun id(path: String): Identifier = Identifier.fromNamespaceAndPath("xaeroregions", path)

data class SyncRequestPayload(val ignored: Boolean = true) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<SyncRequestPayload>(id("sync_request"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, SyncRequestPayload> = StreamCodec.of(
            { _, _ -> }, { SyncRequestPayload() }
        )
    }
}

data class UpsertRegionPayload(val region: Region) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<UpsertRegionPayload>(id("upsert_region"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, UpsertRegionPayload> = StreamCodec.of(
            { buf, payload -> RegionCodecs.writeRegion(buf, payload.region) },
            { buf -> UpsertRegionPayload(RegionCodecs.readRegion(buf)) }
        )
    }
}

data class DeleteRegionPayload(val id: UUID) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<DeleteRegionPayload>(id("delete_region"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, DeleteRegionPayload> = StreamCodec.of(
            { buf, payload -> buf.writeUUID(payload.id) }, { buf -> DeleteRegionPayload(buf.readUUID()) }
        )
    }
}

data class FullSyncPayload(
    val regions: List<Region>,
    val points: List<RegionPointMarker>,
    val customIconIds: List<UUID>
) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<FullSyncPayload>(id("full_sync"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, FullSyncPayload> = StreamCodec.of(
            { buf, payload ->
                buf.writeVarInt(payload.regions.size)
                payload.regions.forEach { RegionCodecs.writeRegion(buf, it) }
                buf.writeVarInt(payload.points.size)
                payload.points.forEach { RegionCodecs.writePoint(buf, it) }
                RegionCodecs.writeUuidList(buf, payload.customIconIds)
            },
            { buf ->
                val regionCount = buf.readVarInt().coerceIn(0, RegionCodecs.MAX_REGIONS_PER_SYNC)
                val regions = List(regionCount) { RegionCodecs.readRegion(buf) }
                val pointCount = buf.readVarInt().coerceIn(0, RegionCodecs.MAX_POINTS_PER_SYNC)
                FullSyncPayload(regions, List(pointCount) { RegionCodecs.readPoint(buf) }, RegionCodecs.readUuidList(buf))
            }
        )
    }
}

data class PermissionPayload(
    val canCreateRegions: Boolean,
    val canManageAllRegions: Boolean,
) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<PermissionPayload>(id("permission"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, PermissionPayload> = StreamCodec.of(
            { buf, payload ->
                buf.writeBoolean(payload.canCreateRegions)
                buf.writeBoolean(payload.canManageAllRegions)
            },
            { buf -> PermissionPayload(buf.readBoolean(), buf.readBoolean()) }
        )
    }
}

data class UpsertPointPayload(val point: RegionPointMarker) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<UpsertPointPayload>(id("upsert_point"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, UpsertPointPayload> = StreamCodec.of(
            { buf, payload -> RegionCodecs.writePoint(buf, payload.point) },
            { buf -> UpsertPointPayload(RegionCodecs.readPoint(buf)) }
        )
    }
}

data class DeletePointPayload(val id: UUID) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<DeletePointPayload>(id("delete_point"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, DeletePointPayload> = StreamCodec.of(
            { buf, payload -> buf.writeUUID(payload.id) }, { buf -> DeletePointPayload(buf.readUUID()) }
        )
    }
}

class IconUploadPayload(val iconId: UUID, val originalName: String, val bytes: ByteArray) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    operator fun component1() = iconId
    operator fun component2() = originalName
    operator fun component3() = bytes
    fun copy(iconId: UUID = this.iconId, originalName: String = this.originalName, bytes: ByteArray = this.bytes) =
        IconUploadPayload(iconId, originalName, bytes)
    override fun equals(other: Any?) = other is IconUploadPayload && iconId == other.iconId && originalName == other.originalName && bytes.contentEquals(other.bytes)
    override fun hashCode() = 31 * (31 * iconId.hashCode() + originalName.hashCode()) + bytes.contentHashCode()
    override fun toString() = "IconUploadPayload(iconId=$iconId, originalName=$originalName, bytes=${Arrays.toString(bytes)})"
    companion object {
        val TYPE = CustomPacketPayload.Type<IconUploadPayload>(id("icon_upload"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, IconUploadPayload> = StreamCodec.of(
            { buf, payload -> buf.writeUUID(payload.iconId); buf.writeUtf(payload.originalName, 96); RegionCodecs.writeIconBytes(buf, payload.bytes) },
            { buf -> IconUploadPayload(buf.readUUID(), buf.readUtf(96), RegionCodecs.readIconBytes(buf)) }
        )
    }
}

data class IconRequestPayload(val iconId: UUID) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    companion object {
        val TYPE = CustomPacketPayload.Type<IconRequestPayload>(id("icon_request"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, IconRequestPayload> = StreamCodec.of(
            { buf, payload -> buf.writeUUID(payload.iconId) }, { buf -> IconRequestPayload(buf.readUUID()) }
        )
    }
}

class IconDataPayload(val iconId: UUID, val originalName: String, val bytes: ByteArray) : CustomPacketPayload {
    override fun type(): CustomPacketPayload.Type<out CustomPacketPayload> = TYPE
    operator fun component1() = iconId
    operator fun component2() = originalName
    operator fun component3() = bytes
    fun copy(iconId: UUID = this.iconId, originalName: String = this.originalName, bytes: ByteArray = this.bytes) =
        IconDataPayload(iconId, originalName, bytes)
    override fun equals(other: Any?) = other is IconDataPayload && iconId == other.iconId && originalName == other.originalName && bytes.contentEquals(other.bytes)
    override fun hashCode() = 31 * (31 * iconId.hashCode() + originalName.hashCode()) + bytes.contentHashCode()
    override fun toString() = "IconDataPayload(iconId=$iconId, originalName=$originalName, bytes=${Arrays.toString(bytes)})"
    companion object {
        val TYPE = CustomPacketPayload.Type<IconDataPayload>(id("icon_data"))
        val STREAM_CODEC: StreamCodec<RegistryFriendlyByteBuf, IconDataPayload> = StreamCodec.of(
            { buf, payload -> buf.writeUUID(payload.iconId); buf.writeUtf(payload.originalName, 96); RegionCodecs.writeIconBytes(buf, payload.bytes) },
            { buf -> IconDataPayload(buf.readUUID(), buf.readUtf(96), RegionCodecs.readIconBytes(buf)) }
        )
    }
}
