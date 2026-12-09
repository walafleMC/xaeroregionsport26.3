package com.example.xaeroregions.server

import java.util.UUID
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class RegionPermissionsTest {
    private val playerId = UUID.fromString("10000000-0000-0000-0000-000000000001")
    private val otherPlayerId = UUID.fromString("20000000-0000-0000-0000-000000000002")

    @Test
    fun `default policy only allows operators to create and manage regions`() {
        val policy = RegionPermissionPolicy(permissionLevel = 2, allowNonOperatorRegionCreation = false)
        assertTrue(RegionPermissions.canCreate(operator = true, policy = policy))
        assertFalse(RegionPermissions.canCreate(operator = false, policy = policy))
        assertTrue(RegionPermissions.canManage(true, false, playerId, otherPlayerId))
        assertFalse(RegionPermissions.canManage(false, false, playerId, playerId))
    }

    @Test
    fun `enabled player regions allow creation but only owner mutation`() {
        val policy = RegionPermissionPolicy(permissionLevel = 2, allowNonOperatorRegionCreation = true)
        assertTrue(RegionPermissions.canCreate(operator = false, policy = policy))
        assertTrue(RegionPermissions.canManage(false, true, playerId, playerId))
        assertFalse(RegionPermissions.canManage(false, true, playerId, otherPlayerId))
        assertFalse(RegionPermissions.canManage(false, true, playerId, null))
        assertTrue(RegionPermissions.canManage(true, true, playerId, otherPlayerId))
    }
}
