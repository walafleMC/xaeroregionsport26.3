package com.example.xaeroregions.client

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class MarkerCollisionIndexTest {
    @Test
    fun `decluttering rejects overlapping markers but keeps separate ones`() {
        val index = MarkerCollisionIndex(enabled = true)
        assertTrue(index.claim(MarkerRect(10, 10, 30, 30)))
        assertFalse(index.claim(MarkerRect(20, 20, 40, 40)))
        assertTrue(index.claim(MarkerRect(50, 50, 70, 70)))
    }

    @Test
    fun `decluttering can be disabled from client config`() {
        val index = MarkerCollisionIndex(enabled = false)
        assertTrue(index.claim(MarkerRect(10, 10, 30, 30)))
        assertTrue(index.claim(MarkerRect(10, 10, 30, 30)))
    }
}
