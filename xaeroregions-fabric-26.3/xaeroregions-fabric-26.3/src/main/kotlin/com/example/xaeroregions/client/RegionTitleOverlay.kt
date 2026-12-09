package com.example.xaeroregions.client

import com.example.xaeroregions.Compat
import com.example.xaeroregions.common.region.Region
import kotlin.math.roundToInt
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry
import net.minecraft.client.DeltaTracker
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.network.chat.Component

object RegionTitleOverlay {
    private const val FADE_IN_TICKS = 12
    private const val DISPLAY_TICKS = 50
    private const val FADE_OUT_TICKS = 24
    private const val TOTAL_TICKS = FADE_IN_TICKS + DISPLAY_TICKS + FADE_OUT_TICKS
    private var title: Component? = null
    private var subtitle: Component? = null
    private var color: Int = 0xFFFFFF
    private var ticksRemaining: Int = 0

    /**
     * Replaces NeoForge's RegisterGuiLayersEvent.registerAboveAll.
     * PORT-CHECK: HudElementRegistry.addLast(Identifier, HudElement); HudElement#extractRenderState(GuiGraphicsExtractor, DeltaTracker).
     */
    fun register() {
        HudElementRegistry.addLast(Compat.id("region_title")) { graphics, deltaTracker -> render(graphics, deltaTracker) }
    }

    fun show(region: Region) {
        title = Component.literal(region.displayName())
        subtitle = region.category?.takeIf { it.isNotBlank() }?.let(Component::literal)
        color = region.argb and 0xFFFFFF
        ticksRemaining = TOTAL_TICKS
    }

    fun tick() {
        if (ticksRemaining > 0 && --ticksRemaining <= 0) {
            title = null
            subtitle = null
        }
    }

    private fun render(graphics: GuiGraphicsExtractor, deltaTracker: DeltaTracker) {
        val currentTitle = title ?: return
        if (ticksRemaining <= 0) return
        val minecraft = Minecraft.getInstance()
        val alpha = opacity(deltaTracker.getGameTimeDeltaPartialTick(false))
        if (alpha <= 8) return
        val font = minecraft.font
        val centerX = minecraft.window.guiScaledWidth / 2
        val titleY = 26
        val titleScale = 1.75f
        val titleColor = alpha shl 24 or color
        // Since 1.21.6 the GUI pose stack is a 2D JOML Matrix3x2fStack: pushMatrix/translate(x, y)/scale(x, y)/popMatrix.
        graphics.pose().pushMatrix()
        graphics.pose().translate(centerX.toFloat(), titleY.toFloat())
        graphics.pose().scale(titleScale, titleScale)
        val titleWidth = font.width(currentTitle)
        graphics.drawText(font, currentTitle, -titleWidth / 2, 0, titleColor, true)
        graphics.pose().popMatrix()
        val currentSubtitle = subtitle ?: return
        val subtitleColor = alpha shl 24 or 0xFFFFFF
        val subtitleWidth = font.width(currentSubtitle)
        graphics.drawText(font, currentSubtitle, centerX - subtitleWidth / 2, titleY + 24, subtitleColor, true)
    }

    private fun opacity(partialTick: Float): Int {
        val age = ticksRemaining.toFloat() - partialTick
        val alpha = if (ticksRemaining > TOTAL_TICKS - FADE_IN_TICKS) {
            (TOTAL_TICKS.toFloat() - age) * 255f / FADE_IN_TICKS
        } else if (ticksRemaining <= FADE_OUT_TICKS) {
            age * 255f / FADE_OUT_TICKS
        } else 255f
        return alpha.roundToInt().coerceIn(0, 255)
    }
}
