package com.example.xaeroregions.server

import com.example.xaeroregions.Compat
import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.network.RegionNetwork
import java.util.UUID
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer

object RegionServerEvents {
    private const val POLL_INTERVAL_TICKS = 10
    private val lastGrant = HashMap<UUID, RegionPermissionGrant>()

    fun register() {
        ServerPlayConnectionEvents.JOIN.register { handler, _, _ ->
            val player = handler.player
            lastGrant[player.uuid] = RegionPermissions.grant(player)
            RegionNetwork.sendFullSync(player)
        }
        ServerPlayConnectionEvents.DISCONNECT.register { handler, _ -> lastGrant.remove(handler.player.uuid) }
        ServerTickEvents.END_SERVER_TICK.register(::onServerTick)
    }

    /**
     * Replaces the NeoForge PlayerTickEvent and PlayerChangeGameModeEvent handlers.
     * Fabric has no game-mode-change event; instead the permission grant is re-checked every 10 ticks and
     * re-sent to the client when it changes (covers /op, /deop and game-mode based rules alike).
     */
    private fun onServerTick(server: MinecraftServer) {
        for (player in server.playerList.players) {
            if (player.tickCount % POLL_INTERVAL_TICKS != 0) continue
            consumeWaitEnterPoints(server, player)
            val grant = RegionPermissions.grant(player)
            if (lastGrant.put(player.uuid, grant) != grant) RegionNetwork.sendPermission(player)
        }
    }

    private fun consumeWaitEnterPoints(server: MinecraftServer, player: ServerPlayer) {
        val dimension = Compat.dimensionId(player.level())
        val removed = RegionSavedData.get(server).consumeWaitEnterPoints(
            player.uuid, dimension, BlockPoint.floorDiv16(player.blockX), BlockPoint.floorDiv16(player.blockZ)
        )
        removed.forEach { RegionNetwork.sendPointDelete(player, it.id) }
    }
}
