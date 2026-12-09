package com.example.xaeroregions.client

import com.example.xaeroregions.network.DeletePointPayload
import com.example.xaeroregions.network.DeleteRegionPayload
import com.example.xaeroregions.network.FullSyncPayload
import com.example.xaeroregions.network.PermissionPayload
import com.example.xaeroregions.network.UpsertPointPayload
import com.example.xaeroregions.network.UpsertRegionPayload
import com.example.xaeroregions.testPoint
import com.example.xaeroregions.testRegion
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ClientNetworkHandlersTest {
    @AfterEach
    fun resetStores() {
        ClientRegionStore.replaceAll(emptyList())
        ClientPointStore.replaceAll(emptyList())
        ClientRegionStore.setPermission(false, false)
    }

    @Test
    fun `full sync and incremental handlers mutate client stores identically`() {
        val region = testRegion()
        val point = testPoint()
        ClientNetworkHandlers.handleFullSync(FullSyncPayload(listOf(region), listOf(point), emptyList()))
        assertEquals(listOf(region), ClientRegionStore.all())
        assertEquals(listOf(point), ClientPointStore.allInDimension(point.dimension))

        val renamed = region.copy(name = "Renamed")
        ClientNetworkHandlers.handleUpsert(UpsertRegionPayload(renamed))
        ClientNetworkHandlers.handlePointUpsert(UpsertPointPayload(point.copy(label = "Updated")))
        assertEquals("Renamed", ClientRegionStore.all().single().name)
        assertEquals("Updated", ClientPointStore.allInDimension(point.dimension).single().label)

        ClientNetworkHandlers.handlePermission(PermissionPayload(true, false))
        assertTrue(ClientRegionStore.canCreateRegions)
        assertFalse(ClientRegionStore.canManageAllRegions)
        assertTrue(ClientRegionStore.canManage(region, region.createdBy))
        assertFalse(ClientRegionStore.canManage(region, point.owner))
        ClientNetworkHandlers.handleDelete(DeleteRegionPayload(region.id))
        ClientNetworkHandlers.handlePointDelete(DeletePointPayload(point.id))
        assertTrue(ClientRegionStore.all().isEmpty())
        assertTrue(ClientPointStore.allInDimension(point.dimension).isEmpty())
        ClientNetworkHandlers.handlePermission(PermissionPayload(false, false))
        assertFalse(ClientRegionStore.canCreateRegions)
        assertFalse(ClientRegionStore.canManageAllRegions)
    }
}
