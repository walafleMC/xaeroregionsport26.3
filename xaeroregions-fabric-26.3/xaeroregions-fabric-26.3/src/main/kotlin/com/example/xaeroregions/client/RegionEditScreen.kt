package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionCategory
import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import com.example.xaeroregions.network.RegionNetwork
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.components.AbstractWidget
import net.minecraft.client.gui.components.Button
import net.minecraft.client.gui.components.EditBox
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import net.minecraft.network.chat.Component

class RegionEditScreen(
    private val parent: Screen,
    private val initial: Region,
    private val isNew: Boolean,
) : Screen(Component.translatable("xaeroregions.screen.editor")) {
    private val tracked = ArrayList<AbstractWidget>()
    private lateinit var nameBox: EditBox
    private lateinit var categoryBox: EditBox
    private lateinit var colorBox: EditBox
    private var suppressColorResponder = false
    private var iconRef = initial.icon
    private var presetIndex = ClientIconCache.predefinedIds().indexOf(initial.icon.id).coerceAtLeast(0)
    private var selectedRgb = initial.argb and 0xFFFFFF
    private var selectedAlpha = (((initial.argb ushr 24) and 0xFF) * initial.opacity).roundToInt().coerceIn(0, 255)
    private var selectedPaletteColumn = -1
    private var selectedPaletteRow = -1
    private var draggingPalette = false
    private var draggingAlpha = false
    private var paletteX = 0
    private var paletteY = 0
    private var paletteW = 0
    private var paletteH = 0
    private var alphaX = 0
    private var alphaY = 0
    private var alphaW = 0
    private var alphaH = 0
    private var previewX = 0
    private var previewY = 0
    private var previewW = 0
    private var previewH = 0

    override fun init() {
        tracked.clear()
        val panelWidth = 244
        val left = width / 2 - panelWidth / 2
        var y = ((height - 252) / 2).coerceAtLeast(18)
        nameBox = EditBox(font, left, y, panelWidth, 20, Component.translatable("xaeroregions.field.name"))
        nameBox.value = initial.name
        track(nameBox)

        y += 28
        categoryBox = EditBox(font, left, y, panelWidth, 20, Component.translatable("xaeroregions.field.category"))
        categoryBox.value = initial.category ?: ""
        track(categoryBox)

        y += 28
        colorBox = EditBox(font, left, y, 140, 20, Component.translatable("xaeroregions.field.hex"))
        colorBox.value = argbHex()
        colorBox.setResponder { value ->
            if (!suppressColorResponder) parseArgb(value)?.let { setSelectedArgb(it, false, true) }
        }
        track(colorBox)
        previewX = left + 148
        previewY = y
        previewW = 42
        previewH = 20

        y += 28
        paletteX = left
        paletteY = y
        paletteW = 196
        paletteH = 50
        y += paletteH + 16
        alphaX = left
        alphaY = y
        alphaW = 196
        alphaH = 10

        y += 22
        track(Button.builder(Component.literal("Category Preset")) {
            val next = RegionCategory.PREDEFINED[Math.floorMod(RegionCategory.PREDEFINED.indexOf(categoryBox.value) + 1, RegionCategory.PREDEFINED.size)]
            categoryBox.value = next
        }.bounds(left, y, 118, 20).build())
        track(Button.builder(Component.literal("Icon: ${iconRef.id.take(8)}")) { button ->
            val ids = ClientIconCache.predefinedIds()
            presetIndex = Math.floorMod(presetIndex + 1, ids.size)
            iconRef = RegionIconRef(RegionIconKind.PREDEFINED, ids[presetIndex])
            button.message = Component.literal("Icon: ${iconRef.id.take(8)}")
        }.bounds(left + 126, y, 118, 20).build())

        y += 24
        track(Button.builder(Component.translatable("xaeroregions.button.upload_icon")) { button ->
            ClientIconUpload.uploadNext()?.let { customId ->
                iconRef = RegionIconRef(RegionIconKind.CUSTOM, customId.toString())
                button.message = Component.literal("Custom: ${customId.toString().take(8)}")
            }
        }.bounds(left, y, 244, 20).build())

        y += 26
        track(Button.builder(Component.translatable("xaeroregions.button.save")) { save() }.bounds(left, y, 76, 20).build())
        track(Button.builder(Component.translatable("xaeroregions.button.cancel")) { ClientCompat.setScreen(parent) }.bounds(left + 84, y, 76, 20).build())
        if (!isNew) {
            track(Button.builder(Component.translatable("xaeroregions.button.delete")) {
                if (!hasClientPermission()) {
                    showPermissionDenied()
                    return@builder
                }
                RegionNetwork.sendRegionDelete(initial.id)
                ClientCompat.setScreen(parent)
            }.bounds(left + 168, y, 76, 20).build())
        }
    }

    private fun track(widget: AbstractWidget) {
        tracked += widget
        addRenderableWidget(widget)
    }

    override fun extractRenderState(graphics: GuiGraphicsExtractor, mouseX: Int, mouseY: Int, partialTick: Float) {
        graphics.fill(0, 0, width, height, 0x66000000)
        val panelLeft = width / 2 - 134
        val panelTop = (nameBox.y - 20).coerceAtLeast(6)
        val panelBottom = (nameBox.y + 258).coerceAtMost(height - 6)
        graphics.fill(panelLeft, panelTop, panelLeft + 268, panelBottom, 0xCC101014.toInt())
        drawBorder(graphics, panelLeft, panelTop, panelLeft + 268, panelBottom, 0xAAFFFFFF.toInt())
        graphics.drawCentered(font, title, width / 2, panelTop + 10, -1)
        graphics.drawText(font, Component.translatable("xaeroregions.field.name"), nameBox.x, nameBox.y - 10, 0xFFE0E0E0.toInt(), false)
        graphics.drawText(font, Component.translatable("xaeroregions.field.category"), categoryBox.x, categoryBox.y - 10, 0xFFE0E0E0.toInt(), false)
        graphics.drawText(font, Component.translatable("xaeroregions.field.hex"), colorBox.x, colorBox.y - 10, 0xFFE0E0E0.toInt(), false)
        graphics.drawText(font, Component.translatable("xaeroregions.field.color"), paletteX, paletteY - 10, 0xFFE0E0E0.toInt(), false)
        graphics.drawText(font, Component.literal("Alpha ${selectedAlpha * 100 / 255}%"), alphaX, alphaY - 10, 0xFFE0E0E0.toInt(), false)
        drawPalette(graphics)
        drawAlphaSlider(graphics)
        drawPreview(graphics)
        tracked.forEach { it.extractRenderState(graphics, mouseX, mouseY, partialTick) }
    }

    // PORT-CHECK: 1.21.9+ passes a MouseButtonEvent (x(), y(), button()) instead of raw doubles.
    override fun mouseClicked(event: MouseButtonEvent, doubleClick: Boolean): Boolean =
        event.button() == 0 && handleColorMouse(event.x(), event.y(), true) || super.mouseClicked(event, doubleClick)

    override fun mouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double): Boolean {
        if (event.button() != 0 || (!draggingPalette && !draggingAlpha)) return super.mouseDragged(event, dragX, dragY)
        handleColorMouse(event.x(), event.y(), false)
        return true
    }

    override fun mouseReleased(event: MouseButtonEvent): Boolean {
        draggingPalette = false
        draggingAlpha = false
        return super.mouseReleased(event)
    }

    override fun onClose() { ClientCompat.setScreen(parent) }

    private fun save() {
        if (!hasClientPermission()) {
            showPermissionDenied()
            return
        }
        val now = System.currentTimeMillis()
        val actor = Minecraft.getInstance().player?.uuid
        val typedColor = parseArgb(colorBox.value)
        RegionNetwork.sendRegionUpsert(initial.copy(
            argb = typedColor ?: selectedArgb(),
            opacity = 1.0f,
            name = nameBox.value.trim().ifBlank { "Unnamed Region" }.take(64),
            category = categoryBox.value.trim().takeIf { it.isNotBlank() }?.take(48),
            icon = iconRef,
            createdAt = if (initial.createdAt == 0L) now else initial.createdAt,
            updatedAt = now,
            createdBy = initial.createdBy ?: actor,
            updatedBy = actor,
        ))
        ClientCompat.setScreen(parent)
    }

    private fun hasClientPermission(): Boolean {
        val playerId = Minecraft.getInstance().player?.uuid
        return if (isNew) ClientRegionStore.canCreateRegions else ClientRegionStore.canManage(initial, playerId)
    }

    private fun showPermissionDenied() {
        ClientCompat.message(Component.translatable("xaeroregions.message.no_permission"), true)
        ClientCompat.setScreen(parent)
    }

    private fun handleColorMouse(mouseX: Double, mouseY: Double, startDrag: Boolean): Boolean {
        if (inside(mouseX, mouseY, paletteX, paletteY, paletteW, paletteH) || draggingPalette) {
            draggingPalette = startDrag || draggingPalette
            selectPalette(mouseX, mouseY)
            return true
        }
        if (inside(mouseX, mouseY, alphaX, alphaY, alphaW, alphaH) || draggingAlpha) {
            draggingAlpha = startDrag || draggingAlpha
            selectAlpha(mouseX)
            return true
        }
        return false
    }

    private fun selectPalette(mouseX: Double, mouseY: Double) {
        val column = (((mouseX - paletteX) / paletteW) * PALETTE_COLUMNS).toInt().coerceIn(0, PALETTE_COLUMNS - 1)
        val row = (((mouseY - paletteY) / paletteH) * PALETTE_ROWS).toInt().coerceIn(0, PALETTE_ROWS - 1)
        selectedPaletteColumn = column
        selectedPaletteRow = row
        selectedRgb = paletteColor(column, row)
        updateColorBox()
    }

    private fun selectAlpha(mouseX: Double) {
        selectedAlpha = ((mouseX - alphaX) / alphaW * 255.0).roundToInt().coerceIn(0, 255)
        updateColorBox()
    }

    private fun drawPalette(graphics: GuiGraphicsExtractor) {
        val cellW = paletteW / PALETTE_COLUMNS
        val cellH = paletteH / PALETTE_ROWS
        for (row in 0 until PALETTE_ROWS) for (column in 0 until PALETTE_COLUMNS) {
            val x1 = paletteX + column * cellW
            val y1 = paletteY + row * cellH
            val x2 = if (column == PALETTE_COLUMNS - 1) paletteX + paletteW else x1 + cellW
            val y2 = if (row == PALETTE_ROWS - 1) paletteY + paletteH else y1 + cellH
            graphics.fill(x1, y1, x2, y2, 0xFF000000.toInt() or paletteColor(column, row))
        }
        drawBorder(graphics, paletteX - 1, paletteY - 1, paletteX + paletteW + 1, paletteY + paletteH + 1, 0xAAFFFFFF.toInt())
        if (selectedPaletteColumn >= 0 && selectedPaletteRow >= 0) {
            val x = paletteX + selectedPaletteColumn * cellW
            val y = paletteY + selectedPaletteRow * cellH
            drawBorder(graphics, x - 1, y - 1, x + cellW + 1, y + cellH + 1, -1)
            drawBorder(graphics, x, y, x + cellW, y + cellH, 0xFF000000.toInt())
        }
    }

    private fun drawAlphaSlider(graphics: GuiGraphicsExtractor) {
        drawChecker(graphics, alphaX, alphaY, alphaW, alphaH)
        for (i in 0 until alphaW) {
            val alpha = (i * 255 / (alphaW - 1)).coerceIn(0, 255)
            graphics.fill(alphaX + i, alphaY, alphaX + i + 1, alphaY + alphaH, alpha shl 24 or selectedRgb)
        }
        drawBorder(graphics, alphaX - 1, alphaY - 1, alphaX + alphaW + 1, alphaY + alphaH + 1, 0xAAFFFFFF.toInt())
        val handleX = alphaX + selectedAlpha * (alphaW - 1) / 255
        graphics.fill(handleX - 1, alphaY - 4, handleX + 2, alphaY + alphaH + 4, -1)
        graphics.fill(handleX, alphaY - 3, handleX + 1, alphaY + alphaH + 3, 0xFF000000.toInt())
    }

    private fun drawPreview(graphics: GuiGraphicsExtractor) {
        drawChecker(graphics, previewX, previewY, previewW, previewH)
        graphics.fill(previewX, previewY, previewX + previewW, previewY + previewH, selectedArgb())
        drawBorder(graphics, previewX - 1, previewY - 1, previewX + previewW + 1, previewY + previewH + 1, 0xAAFFFFFF.toInt())
    }

    private fun drawChecker(graphics: GuiGraphicsExtractor, x: Int, y: Int, w: Int, h: Int) {
        val size = 4
        var cy = y
        while (cy < y + h) {
            var cx = x
            while (cx < x + w) {
                val light = ((cx - x) / size + (cy - y) / size) % 2 == 0
                graphics.fill(cx, cy, (cx + size).coerceAtMost(x + w), (cy + size).coerceAtMost(y + h), if (light) 0xFFB8B8B8.toInt() else 0xFF686868.toInt())
                cx += size
            }
            cy += size
        }
    }

    private fun drawBorder(graphics: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, color: Int) {
        graphics.fill(x1, y1, x2, y1 + 1, color)
        graphics.fill(x1, y2 - 1, x2, y2, color)
        graphics.fill(x1, y1, x1 + 1, y2, color)
        graphics.fill(x2 - 1, y1, x2, y2, color)
    }

    private fun selectedArgb(): Int = selectedAlpha.coerceIn(0, 255) shl 24 or selectedRgb

    private fun setSelectedArgb(argb: Int, updateText: Boolean, clearPaletteMarker: Boolean) {
        selectedRgb = argb and 0xFFFFFF
        selectedAlpha = argb ushr 24 and 0xFF
        if (clearPaletteMarker) { selectedPaletteColumn = -1; selectedPaletteRow = -1 }
        if (updateText) updateColorBox()
    }

    private fun updateColorBox() {
        suppressColorResponder = true
        colorBox.value = argbHex()
        suppressColorResponder = false
    }

    private fun argbHex(): String = selectedArgb().toUInt().toString(16).padStart(8, '0').uppercase(Locale.ROOT)

    private fun parseArgb(value: String): Int? = runCatching {
        when (val clean = value.trim().removePrefix("#")) {
            else -> when (clean.length) {
                6 -> selectedAlpha shl 24 or clean.toInt(16)
                8 -> clean.toULong(16).toInt()
                else -> null
            }
        }
    }.getOrNull()

    private fun paletteColor(column: Int, row: Int): Int {
        if (column == 13) {
            val gray = GRAYS[row.coerceIn(GRAYS.indices)]
            return gray shl 16 or (gray shl 8) or gray
        }
        return hsvToRgb(column.toDouble() / 12.0, SATURATION_ROWS[row.coerceIn(SATURATION_ROWS.indices)], VALUE_ROWS[row.coerceIn(VALUE_ROWS.indices)])
    }

    private fun hsvToRgb(hue: Double, saturation: Double, value: Double): Int {
        val h = hue * 6.0 % 6.0
        val c = value * saturation
        val x = c * (1.0 - abs(h % 2.0 - 1.0))
        val m = value - c
        val (r, g, b) = when (h.toInt()) {
            0 -> Triple(c, x, 0.0)
            1 -> Triple(x, c, 0.0)
            2 -> Triple(0.0, c, x)
            3 -> Triple(0.0, x, c)
            4 -> Triple(x, 0.0, c)
            else -> Triple(c, 0.0, x)
        }
        return ((r + m) * 255.0).roundToInt().coerceIn(0, 255) shl 16 or
            (((g + m) * 255.0).roundToInt().coerceIn(0, 255) shl 8) or
            ((b + m) * 255.0).roundToInt().coerceIn(0, 255)
    }

    private fun inside(mouseX: Double, mouseY: Double, x: Int, y: Int, w: Int, h: Int): Boolean =
        mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + h

    private companion object {
        const val PALETTE_COLUMNS = 14
        const val PALETTE_ROWS = 5
        val SATURATION_ROWS = doubleArrayOf(0.38, 0.62, 0.86, 1.0, 0.82)
        val VALUE_ROWS = doubleArrayOf(1.0, 1.0, 0.9, 0.72, 0.48)
        val GRAYS = intArrayOf(255, 210, 150, 88, 28)
    }
}
