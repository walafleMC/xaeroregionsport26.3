package com.example.xaeroregions.network

import com.example.xaeroregions.Compat
import com.example.xaeroregions.XaeroRegionsMod
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionPointMarker
import com.example.xaeroregions.server.IconStorage
import com.example.xaeroregions.server.RegionMutationSecurity
import com.example.xaeroregions.server.RegionPermissions
import com.example.xaeroregions.server.RegionSavedData
import java.util.UUID
import net.fabricmc.api.EnvType
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.network.chat.Component
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

/**
 * Fabric networking. Handlers registered with ServerPlayNetworking already run on the server thread,
 * so (unlike the NeoForge version) no enqueueWork is needed.
 *
 * Client-bound handlers are registered in [com.example.xaeroregions.client.XaeroRegionsClientMod].
 * PORT-CHECK: names from the 26.1/26.2 Fabric docs (PayloadTypeRegistry.clientboundPlay()/serverboundPlay()).
 */
object RegionNetwork {

    fun registerPayloadTypes() {
        val toServer = PayloadTypeRegistry.serverboundPlay()
        val toClient = PayloadTypeRegistry.clientboundPlay()

        toServer.register(SyncRequestPayload.TYPE, SyncRequestPayload.STREAM_CODEC)
        toServer.register(IconUploadPayload.TYPE, IconUploadPayload.STREAM_CODEC)

        // Bidirectional in the NeoForge version (client -> server edit, server -> client broadcast).
        toServer.register(UpsertRegionPayload.TYPE, UpsertRegionPayload.STREAM_CODEC)
        toClient.register(UpsertRegionPayload.TYPE, UpsertRegionPayload.STREAM_CODEC)
        toServer.register(DeleteRegionPayload.TYPE, DeleteRegionPayload.STREAM_CODEC)
        toClient.register(DeleteRegionPayload.TYPE, DeleteRegionPayload.STREAM_CODEC)
        toServer.register(IconRequestPayload.TYPE, IconRequestPayload.STREAM_CODEC)
        toClient.register(IconRequestPayload.TYPE, IconRequestPayload.STREAM_CODEC)

        toClient.register(UpsertPointPayload.TYPE, UpsertPointPayload.STREAM_CODEC)
        toClient.register(DeletePointPayload.TYPE, DeletePointPayload.STREAM_CODEC)
        toClient.register(FullSyncPayload.TYPE, FullSyncPayload.STREAM_CODEC)
        toClient.register(PermissionPayload.TYPE, PermissionPayload.STREAM_CODEC)
        toClient.register(IconDataPayload.TYPE, IconDataPayload.STREAM_CODEC)
    }

    fun registerServerReceivers() {
        ServerPlayNetworking.registerGlobalReceiver(SyncRequestPayload.TYPE) { _, context -> sendFullSync(context.player()) }
        ServerPlayNetworking.registerGlobalReceiver(UpsertRegionPayload.TYPE) { payload, context -> handleUpsert(payload, context.player()) }
        ServerPlayNetworking.registerGlobalReceiver(DeleteRegionPayload.TYPE) { payload, context -> handleDelete(payload, context.player()) }
        ServerPlayNetworking.registerGlobalReceiver(IconUploadPayload.TYPE) { payload, context -> handleIconUpload(payload, context.player()) }
        ServerPlayNetworking.registerGlobalReceiver(IconRequestPayload.TYPE) { payload, context -> handleIconRequest(payload, context.player()) }
    }

    // ---- client -> server ----
    // These are only called from client code; ClientPlayNetworking is referenced through a holder so the
    // dedicated server never loads client-only classes.
    fun requestSyncFromClient() = ClientSender.send(SyncRequestPayload())
    fun sendRegionUpsert(region: Region) = ClientSender.send(UpsertRegionPayload(region))
    fun sendRegionDelete(id: UUID) = ClientSender.send(DeleteRegionPayload(id))
    fun sendIconUpload(payload: IconUploadPayload) = ClientSender.send(payload)
    fun sendIconRequest(iconId: UUID) = ClientSender.send(IconRequestPayload(iconId))

    // ---- server -> client ----

    fun sendFullSync(player: ServerPlayer) {
        val data = RegionSavedData.get(Compat.server(player))
        ServerPlayNetworking.send(player, FullSyncPayload(data.allRegionsVisibleTo(player.uuid), data.allPointsFor(player.uuid), data.allCustomIconIds()))
        sendPermission(player)
    }

    fun sendPermission(player: ServerPlayer) {
        val grant = RegionPermissions.grant(player)
        ServerPlayNetworking.send(player, PermissionPayload(grant.canCreateRegions, grant.canManageAllRegions))
    }

    fun sendRegionUpsertToPlayer(player: ServerPlayer, region: Region) = ServerPlayNetworking.send(player, UpsertRegionPayload(region))
    fun sendRegionDeleteToPlayer(player: ServerPlayer, id: UUID) = ServerPlayNetworking.send(player, DeleteRegionPayload(id))
    fun sendPointUpsert(player: ServerPlayer, point: RegionPointMarker) = ServerPlayNetworking.send(player, UpsertPointPayload(point))
    fun sendPointDelete(player: ServerPlayer, id: UUID) = ServerPlayNetworking.send(player, DeletePointPayload(id))

    private fun sendToAll(server: MinecraftServer, payload: net.minecraft.network.protocol.common.custom.CustomPacketPayload) {
        server.playerList.players.forEach { ServerPlayNetworking.send(it, payload) }
    }

    private fun deny(player: ServerPlayer) {
        player.connection.disconnect(Component.translatable("xaeroregions.message.no_permission"))
    }

    private fun handleUpsert(payload: UpsertRegionPayload, player: ServerPlayer) {
        runCatching {
            val server = Compat.server(player)
            val data = RegionSavedData.get(server)
            val existing = data.region(payload.region.id)
            val allowed = if (existing == null) RegionPermissions.canCreate(player) else RegionPermissions.canManage(player, existing)
            if (!allowed) return deny(player)
            val sanitized = RegionMutationSecurity.prepareUpsert(payload.region, existing, player.uuid, System.currentTimeMillis())
            data.upsert(sanitized)
            server.playerList.players.forEach { target ->
                if (data.isRegionHiddenFor(target.uuid, sanitized.id)) {
                    ServerPlayNetworking.send(target, DeleteRegionPayload(sanitized.id))
                } else {
                    ServerPlayNetworking.send(target, UpsertRegionPayload(sanitized))
                }
            }
        }.onFailure { XaeroRegionsMod.LOGGER.warn("Failed to upsert Xaero region", it) }
    }

    private fun handleDelete(payload: DeleteRegionPayload, player: ServerPlayer) {
        val server = Compat.server(player)
        val data = RegionSavedData.get(server)
        val existing = data.region(payload.id) ?: return
        if (!RegionPermissions.canManage(player, existing)) return deny(player)
        if (data.delete(payload.id)) sendToAll(server, payload)
    }

    private fun handleIconUpload(payload: IconUploadPayload, player: ServerPlayer) {
        val server = Compat.server(player)
        val grant = RegionPermissions.grant(player)
        val data = RegionSavedData.get(server)
        if (!grant.canCreateRegions || data.customIconName(payload.iconId) != null && !grant.canManageAllRegions) return deny(player)
        val result = IconStorage.save(server, payload.iconId, payload.originalName, payload.bytes)
        val error = result.exceptionOrNull()
        if (error != null) {
            XaeroRegionsMod.LOGGER.warn("Rejected custom icon ${payload.iconId} from ${Compat.playerName(player)}: ${error.message}")
            return
        }
        val name = result.getOrThrow()
        data.rememberIcon(payload.iconId, name)
        sendToAll(server, IconDataPayload(payload.iconId, name, payload.bytes))
    }

    private fun handleIconRequest(payload: IconRequestPayload, player: ServerPlayer) {
        val server = Compat.server(player)
        val data = RegionSavedData.get(server)
        val bytes = IconStorage.load(server, payload.iconId) ?: return
        val name = data.customIconName(payload.iconId) ?: "${payload.iconId}.png"
        ServerPlayNetworking.send(player, IconDataPayload(payload.iconId, name, bytes))
    }

    /** Keeps the client-only ClientPlayNetworking class out of the server's class loading path. */
    private object ClientSender {
        fun send(payload: net.minecraft.network.protocol.common.custom.CustomPacketPayload) {
            check(FabricLoader.getInstance().environmentType == EnvType.CLIENT) { "Client packets can only be sent from the client." }
            net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking.send(payload)
        }
    }
}
