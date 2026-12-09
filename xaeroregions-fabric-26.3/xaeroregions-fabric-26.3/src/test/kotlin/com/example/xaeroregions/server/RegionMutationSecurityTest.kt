package com.example.xaeroregions.server

import com.example.xaeroregions.testRegion
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RegionMutationSecurityTest {
    private val actor = UUID.fromString("70000000-0000-0000-0000-000000000007")
    private val spoofedOwner = UUID.fromString("80000000-0000-0000-0000-000000000008")

    @Test
    fun `server assigns ownership when a region is created`() {
        val secured = RegionMutationSecurity.prepareUpsert(
            testRegion().copy(createdAt = 1L, createdBy = spoofedOwner),
            existing = null,
            actor = actor,
            now = 500L,
        )
        assertEquals(actor, secured.createdBy)
        assertEquals(500L, secured.createdAt)
        assertEquals(actor, secured.updatedBy)
        assertEquals(500L, secured.updatedAt)
    }

    @Test
    fun `editing cannot replace the original owner`() {
        val existing = testRegion()
        val secured = RegionMutationSecurity.prepareUpsert(
            existing.copy(name = "Updated", createdAt = 1L, createdBy = spoofedOwner),
            existing = existing,
            actor = actor,
            now = 600L,
        )
        assertEquals(existing.createdBy, secured.createdBy)
        assertEquals(existing.createdAt, secured.createdAt)
        assertEquals(actor, secured.updatedBy)
        assertEquals("Updated", secured.name)
    }
}
