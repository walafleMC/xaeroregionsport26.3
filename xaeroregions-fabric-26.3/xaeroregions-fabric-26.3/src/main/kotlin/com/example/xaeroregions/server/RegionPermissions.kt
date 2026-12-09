package com.example.xaeroregions.server

import com.example.xaeroregions.common.region.Region
import java.util.UUID
import com.example.xaeroregions.Compat
import net.minecraft.server.level.ServerPlayer

object RegionPermissions {
    fun grant(player: ServerPlayer): RegionPermissionGrant {
        val policy = RegionServerConfig.policy()
        val operator = Compat.hasPermissionLevel(player, policy.permissionLevel)
        return RegionPermissionGrant(
            canCreateRegions = operator || policy.allowNonOperatorRegionCreation,
            canManageAllRegions = operator,
        )
    }

    fun canCreate(player: ServerPlayer): Boolean = grant(player).canCreateRegions

    fun canManage(player: ServerPlayer, region: Region): Boolean {
        val policy = RegionServerConfig.policy()
        return canManage(
            Compat.hasPermissionLevel(player, policy.permissionLevel),
            policy.allowNonOperatorRegionCreation,
            player.uuid,
            region.createdBy,
        )
    }

    fun canAdminister(player: ServerPlayer): Boolean {
        val policy = RegionServerConfig.policy()
        return Compat.hasPermissionLevel(player, policy.permissionLevel)
    }

    internal fun canCreate(operator: Boolean, policy: RegionPermissionPolicy): Boolean =
        operator || policy.allowNonOperatorRegionCreation

    internal fun canManage(operator: Boolean, allowPlayerRegions: Boolean, playerId: UUID, ownerId: UUID?): Boolean =
        operator || allowPlayerRegions && ownerId == playerId
}

data class RegionPermissionGrant(
    val canCreateRegions: Boolean,
    val canManageAllRegions: Boolean,
)
