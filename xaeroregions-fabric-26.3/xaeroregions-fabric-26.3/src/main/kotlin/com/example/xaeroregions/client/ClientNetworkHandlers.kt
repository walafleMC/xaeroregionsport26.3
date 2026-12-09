package com.example.xaeroregions.client

import com.example.xaeroregions.network.DeletePointPayload
import com.example.xaeroregions.network.DeleteRegionPayload
import com.example.xaeroregions.network.FullSyncPayload
import com.example.xaeroregions.network.IconDataPayload
import com.example.xaeroregions.network.PermissionPayload
import com.example.xaeroregions.network.RegionNetwork
import com.example.xaeroregions.network.UpsertPointPayload
import com.example.xaeroregions.network.UpsertRegionPayload
import java.util.UUID

object ClientNetworkHandlers {
    fun handleFullSync(payload: FullSyncPayload) {
        ClientRegionStore.replaceAll(payload.regions)
        ClientPointStore.replaceAll(payload.points)
        payload.customIconIds.filterNot(ClientIconCache::hasCustom).forEach(RegionNetwork::sendIconRequest)
    }

    fun handleUpsert(payload: UpsertRegionPayload) {
        ClientRegionStore.upsert(payload.region)
        payload.region.icon.customIdOrNull()?.let {
            if (!ClientIconCache.hasCustom(it)) RegionNetwork.sendIconRequest(it)
        }
    }

    fun handleDelete(payload: DeleteRegionPayload) {
        ClientRegionStore.remove(payload.id)
    }
    fun handlePointUpsert(payload: UpsertPointPayload) = ClientPointStore.upsert(payload.point)
    fun handlePointDelete(payload: DeletePointPayload) = ClientPointStore.remove(payload.id)
    fun handlePermission(payload: PermissionPayload) = ClientRegionStore.setPermission(
        payload.canCreateRegions,
        payload.canManageAllRegions,
    )
    fun handleIconData(payload: IconDataPayload) = ClientIconCache.putCustom(payload.iconId, payload.bytes)

    fun requestMissingIcon(iconId: UUID) {
        if (!ClientIconCache.hasCustom(iconId)) RegionNetwork.sendIconRequest(iconId)
    }
}
