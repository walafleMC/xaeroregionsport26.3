package com.example.xaeroregions.network

import com.example.xaeroregions.testPoint
import com.example.xaeroregions.testRegion
import io.netty.buffer.Unpooled
import net.minecraft.network.FriendlyByteBuf
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class RegionCodecsTest {
    @Test
    fun `region packet codec round trips protocol fields`() {
        val region = testRegion()
        val backing = Unpooled.buffer()
        try {
            val buffer = FriendlyByteBuf(backing)
            RegionCodecs.writeRegion(buffer, region)
            assertEquals(region, RegionCodecs.readRegion(buffer))
            assertEquals(0, buffer.readableBytes())
        } finally {
            backing.release()
        }
    }

    @Test
    fun `point packet codec round trips protocol fields`() {
        val point = testPoint()
        val backing = Unpooled.buffer()
        try {
            val buffer = FriendlyByteBuf(backing)
            RegionCodecs.writePoint(buffer, point)
            assertEquals(point, RegionCodecs.readPoint(buffer))
            assertEquals(0, buffer.readableBytes())
        } finally {
            backing.release()
        }
    }
}
