package com.example.xaeroregions.server

import com.example.xaeroregions.common.region.Region
import java.util.UUID

/** Applies ownership metadata that clients are never allowed to choose or replace. */
object RegionMutationSecurity {
    fun prepareUpsert(incoming: Region, existing: Region?, actor: UUID, now: Long): Region {
        val ownershipSafe = if (existing == null) {
            incoming.copy(createdAt = now, createdBy = actor)
        } else {
            incoming.copy(createdAt = existing.createdAt, createdBy = existing.createdBy)
        }
        return ownershipSafe.withServerMetadata(actor, now)
    }
}
