package com.example.xaeroregions.client

import com.example.xaeroregions.network.DeletePointPayload
import com.example.xaeroregions.network.DeleteRegionPayload
import com.example.xaeroregions.network.FullSyncPayload
import com.example.xaeroregions.network.IconDataPayload
import com.example.xaeroregions.network.IconRequestPayload
import com.example.xaeroregions.network.PermissionPayload
import com.example.xaeroregions.network.UpsertPointPayload
import com.example.xaeroregions.network.UpsertRegionPayload
import net.fabricmc.api.ClientModInitializer
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking

class XaeroRegionsClientMod : ClientModInitializer {
    override fun onInitializeClient() {
        // Handlers run on the client thread (Fabric dispatches them there).
        ClientPlayNetworking.registerGlobalReceiver(FullSyncPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handleFullSync(payload) }
        ClientPlayNetworking.registerGlobalReceiver(UpsertRegionPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handleUpsert(payload) }
        ClientPlayNetworking.registerGlobalReceiver(DeleteRegionPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handleDelete(payload) }
        ClientPlayNetworking.registerGlobalReceiver(UpsertPointPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handlePointUpsert(payload) }
        ClientPlayNetworking.registerGlobalReceiver(DeletePointPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handlePointDelete(payload) }
        ClientPlayNetworking.registerGlobalReceiver(PermissionPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handlePermission(payload) }
        ClientPlayNetworking.registerGlobalReceiver(IconDataPayload.TYPE) { payload, _ -> ClientNetworkHandlers.handleIconData(payload) }
        ClientPlayNetworking.registerGlobalReceiver(IconRequestPayload.TYPE) { payload, _ -> ClientNetworkHandlers.requestMissingIcon(payload.iconId) }

        ClientEvents.register()
        RegionTitleOverlay.register()
    }
}
