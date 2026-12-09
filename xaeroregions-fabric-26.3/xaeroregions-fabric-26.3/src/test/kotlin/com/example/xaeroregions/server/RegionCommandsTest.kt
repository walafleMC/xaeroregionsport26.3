package com.example.xaeroregions.server

import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.testRegion
import java.lang.reflect.InvocationTargetException
import java.util.UUID
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Test

class RegionCommandsTest {
    private val resolver = RegionCommands::class.java.getDeclaredMethod("resolveRegion", RegionSavedData::class.java, String::class.java).apply {
        isAccessible = true
    }

    @Test
    fun `command region argument accepts UUID name and suggested suffix`() {
        val id = UUID.fromString("abcdef12-0000-0000-0000-000000000001")
        val region = testRegion(id = id, name = "Capital City")
        val data = RegionSavedData().apply { upsert(region) }

        assertEquals(region, resolve(data, id.toString()))
        assertEquals(region, resolve(data, "capital city"))
        assertEquals(region, resolve(data, "Capital City (abcdef12)"))
        assertEquals(region, resolve(data, "abcdef12"))
    }

    @Test
    fun `command region argument rejects an ambiguous name`() {
        val data = RegionSavedData().apply {
            upsert(testRegion(UUID.fromString("11111111-0000-0000-0000-000000000001"), "Duplicate"))
            upsert(testRegion(UUID.fromString("22222222-0000-0000-0000-000000000002"), "Duplicate"))
        }
        assertThrows(InvocationTargetException::class.java) { resolver.invoke(RegionCommands, data, "Duplicate") }
    }

    private fun resolve(data: RegionSavedData, input: String): Region = resolver.invoke(RegionCommands, data, input) as Region
}
