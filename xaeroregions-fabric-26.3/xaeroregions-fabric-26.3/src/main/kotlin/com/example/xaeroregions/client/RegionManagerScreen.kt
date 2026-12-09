package com.example.xaeroregions.client

import com.example.xaeroregions.network.RegionNetwork
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

class RegionManagerScreen(private val parent: Screen) : Screen(Component.translatable("xaeroregions.screen.manager")) {
    // Screen#renderables is not accessible without NeoForge's access transformer, so widgets are tracked here
    // and drawn manually (this screen draws its own backdrop instead of the vanilla blurred one).
    private val tracked = ArrayList<AbstractWidget>()
    private var index = 0
    private var dimension = ""

    override fun init() {
        dimension = XaeroMapAccess.state(parent)?.dimension ?: ""
        rebuildButtons()
    }

    private fun rebuildButtons() {
        clearWidgets()
        tracked.clear()
        val regions = editableRegions()
        if (regions.isNotEmpty()) index = index.coerceIn(0, regions.lastIndex) else index = 0
        val left = width / 2 - 110
        val y = height / 2 + 38
        track(Button.builder(Component.translatable("xaeroregions.button.previous")) {
            if (regions.isNotEmpty()) {
                index = Math.floorMod(index - 1, regions.size)
                rebuildButtons()
            }
        }.bounds(left, y, 70, 20).build())
        track(Button.builder(Component.translatable("xaeroregions.button.next")) {
            if (regions.isNotEmpty()) {
                index = Math.floorMod(index + 1, regions.size)
                rebuildButtons()
            }
        }.bounds(left + 75, y, 70, 20).build())
        track(Button.builder(Component.translatable("xaeroregions.button.cancel")) {
            ClientCompat.setScreen(parent)
        }.bounds(left + 150, y, 70, 20).build())
        if (regions.isNotEmpty()) {
            val selected = regions[index.coerceIn(0, regions.lastIndex)]
            track(Button.builder(Component.literal("Edit")) {
                ClientCompat.setScreen(RegionEditScreen(parent, selected, false))
            }.bounds(left, y + 24, 108, 20).build())
            track(Button.builder(Component.translatable("xaeroregions.button.delete")) {
                RegionNetwork.sendRegionDelete(selected.id)
                ClientCompat.setScreen(parent)
            }.bounds(left + 112, y + 24, 108, 20).build())
        }
    }

    private fun track(widget: AbstractWidget) {
        tracked += widget
        addRenderableWidget(widget)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(0, 0, width, height, 0x66000000)
        graphics.drawCentered(font, title, width / 2, height / 2 - 88, -1)
        val regions = editableRegions()
        if (regions.isEmpty()) {
            graphics.drawCentered(font, Component.translatable("xaeroregions.message.no_regions"), width / 2, height / 2 - 18, 0xFFE0E0E0.toInt())
        } else {
            val selected = regions[index.coerceIn(0, regions.lastIndex)]
            graphics.drawCentered(font, selected.displayName(), width / 2, height / 2 - 40, -1)
            graphics.drawCentered(font, selected.category ?: "No category", width / 2, height / 2 - 25, 0xFFB8D7FF.toInt())
            graphics.drawCentered(font, "${selected.vertices.size} points | ${index + 1}/${regions.size}", width / 2, height / 2 - 10, 0xFFE0E0E0.toInt())
        }
        tracked.forEach { it.extractRenderState(graphics, mouseX, mouseY, partialTick) }
    }

    override fun onClose() {
        ClientCompat.setScreen(parent)
    }

    private fun editableRegions() = ClientRegionStore.allInDimension(dimension).filter {
        ClientRegionStore.canManage(it, minecraft?.player?.uuid)
    }
}
