package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.BlockPoint
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionGeometry
import com.example.xaeroregions.common.region.RegionIconRef
import java.util.UUID
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt
import net.minecraft.client.Minecraft
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

object RegionToolController {
    private var selecting = false
    private var lastMouseX = 0.0
    private var lastMouseY = 0.0
    private val points = arrayListOf<BlockPoint>()

    // The two map buttons used to be vanilla Button widgets added through NeoForge's ScreenEvent.Init.Post.
    // On Fabric they are drawn and hit-tested by hand, which avoids depending on the screen widget-list API.
    private const val BUTTON_Y_OFFSET = 24
    private const val BUTTON_HEIGHT = 20
    private const val REGION_BUTTON_X = 2
    private const val REGION_BUTTON_W = 22
    private const val NAMES_BUTTON_X = 28
    private const val NAMES_BUTTON_W = 96

    fun onInit(screen: Screen) {
        // nothing to create; kept so ClientEvents mirrors the old init hook
    }

    fun renderButtons(screen: Screen, graphics: GuiGraphicsExtractor, mouseX: Double, mouseY: Double) {
        val font = Minecraft.getInstance().font
        val y = screen.height - BUTTON_Y_OFFSET
        if (canCreate()) drawButton(graphics, font, REGION_BUTTON_X, y, REGION_BUTTON_W, Component.literal("R"), mouseX, mouseY)
        drawButton(graphics, font, NAMES_BUTTON_X, y, NAMES_BUTTON_W, namesButtonText(ClientDisplaySettings.showRegionNames()), mouseX, mouseY)
    }

    private fun drawButton(
        graphics: GuiGraphicsExtractor,
        font: net.minecraft.client.gui.Font,
        x: Int,
        y: Int,
        w: Int,
        label: Component,
        mouseX: Double,
        mouseY: Double,
    ) {
        val hovered = mouseX >= x && mouseX < x + w && mouseY >= y && mouseY < y + BUTTON_HEIGHT
        graphics.fill(x, y, x + w, y + BUTTON_HEIGHT, if (hovered) 0xFF5A5A66.toInt() else 0xFF2B2B30.toInt())
        graphics.fill(x, y, x + w, y + 1, 0xFFE0E0E0.toInt())
        graphics.fill(x, y + BUTTON_HEIGHT - 1, x + w, y + BUTTON_HEIGHT, 0xFFE0E0E0.toInt())
        graphics.fill(x, y, x + 1, y + BUTTON_HEIGHT, 0xFFE0E0E0.toInt())
        graphics.fill(x + w - 1, y, x + w, y + BUTTON_HEIGHT, 0xFFE0E0E0.toInt())
        graphics.drawCentered(font, label, x + w / 2, y + (BUTTON_HEIGHT - font.lineHeight) / 2 + 1, -1)
    }

    /** Returns true when the click landed on one of the two map buttons and was handled. */
    private fun onButtonClick(screen: Screen, mouseX: Double, mouseY: Double, button: Int): Boolean {
        if (button != 0) return false
        val y = screen.height - BUTTON_Y_OFFSET
        if (mouseY < y || mouseY >= y + BUTTON_HEIGHT) return false
        if (canCreate() && mouseX >= REGION_BUTTON_X && mouseX < REGION_BUTTON_X + REGION_BUTTON_W) {
            if (ClientCompat.shiftDown()) ClientCompat.setScreen(RegionManagerScreen(screen)) else startSelection()
            return true
        }
        if (mouseX >= NAMES_BUTTON_X && mouseX < NAMES_BUTTON_X + NAMES_BUTTON_W) {
            val enabled = ClientDisplaySettings.toggleRegionNames()
            ClientCompat.message(
                Component.translatable(if (enabled) "xaeroregions.message.names_shown" else "xaeroregions.message.names_hidden"),
                true,
            )
            return true
        }
        return false
    }

    fun onMousePressed(screen: Screen, button: Int, mouseX: Double = lastMouseX, mouseY: Double = lastMouseY): Boolean {
        if (!XaeroMapAccess.isMapScreen(screen)) return false
        rememberMouse(mouseX, mouseY)
        if (onButtonClick(screen, mouseX, mouseY, button)) return true
        if (!selecting) return false
        if (!canCreate()) { cancelSelection(); return false }
        return when (button) {
            0 -> true
            1 -> { finishSelection(screen); true }
            2 -> { addScreenPoint(screen, mouseX, mouseY, true); true }
            else -> false
        }
    }

    fun onMouseDragged(screen: Screen, button: Int, mouseX: Double = lastMouseX, mouseY: Double = lastMouseY): Boolean {
        if (!selecting || !XaeroMapAccess.isMapScreen(screen)) return false
        rememberMouse(mouseX, mouseY)
        if (!canCreate()) { cancelSelection(); return false }
        return button == 2 || button == 0
    }

    fun onMouseReleased(screen: Screen, button: Int, mouseX: Double = lastMouseX, mouseY: Double = lastMouseY): Boolean {
        if (!selecting || !XaeroMapAccess.isMapScreen(screen)) return false
        rememberMouse(mouseX, mouseY)
        if (!canCreate()) { cancelSelection(); return false }
        return button == 2 || button == 0 || button == 1
    }

    fun onMouseScrolled(screen: Screen, mouseX: Double = lastMouseX, mouseY: Double = lastMouseY): Boolean {
        rememberMouse(mouseX, mouseY)
        return false
    }

    fun onKeyPressed(screen: Screen, keyCode: Int): Boolean {
        if (!XaeroMapAccess.isMapScreen(screen)) return false
        return when {
            keyCode == 256 && selecting -> { selecting = false; points.clear(); true }
            keyCode == 82 && canCreate() -> {
                if (ClientCompat.shiftDown()) ClientCompat.setScreen(RegionManagerScreen(screen)) else startSelection()
                true
            }
            (keyCode == 257 || keyCode == 335) && selecting -> { finishSelection(screen); true }
            keyCode == 80 && selecting -> { addScreenPoint(screen, lastMouseX, lastMouseY, true); true }
            keyCode == 69 && canCreate() -> { editRegionAtCursor(screen, true); true }
            keyCode == 84 && canCreate() -> {
                if (!editRegionAtCursor(screen, false)) ClientCompat.setScreen(RegionManagerScreen(screen))
                true
            }
            (keyCode == 259 || keyCode == 261) && selecting -> {
                if (points.isNotEmpty()) {
                    points.removeAt(points.lastIndex)
                    ClientCompat.message(Component.translatable("xaeroregions.message.selection_undo", points.size), true)
                }
                true
            }
            else -> false
        }
    }

    fun onMapRenderTick(screen: Screen, mouseX: Double = lastMouseX, mouseY: Double = lastMouseY) {
        rememberMouse(mouseX, mouseY)
        if (selecting && XaeroMapAccess.isMapScreen(screen) && !canCreate()) cancelSelection()
    }

    fun renderSelectionPreview(screen: Screen, graphics: GuiGraphicsExtractor, state: MapScreenState) {
        if (!selecting) return
        val font = Minecraft.getInstance().font
        graphics.fill(130, screen.height - 24, 412, screen.height - 4, 0xAA000000.toInt())
        graphics.drawText(font, Component.translatable("xaeroregions.message.selection_hint"), 136, screen.height - 18, -1, false)
        val previewPoint = screenPoint(screen, lastMouseX, lastMouseY)
        val previewPath = previewPoint?.let { points + it } ?: points
        val path = if (previewPath.size >= 3) smoothClosedPath(previewPath) else simplified(previewPath)
        drawPath(graphics, state, path, path.size >= 3, -855649946)
        previewPoint?.let {
            val x = state.worldToScreenX(screen, it.x.toDouble())
            val y = state.worldToScreenY(screen, it.z.toDouble())
            graphics.fill(x - 5, y, x + 6, y + 1, -295246849)
            graphics.fill(x, y - 5, x + 1, y + 6, -295246849)
        }
        for (point in points) {
            val x = state.worldToScreenX(screen, point.x.toDouble())
            val y = state.worldToScreenY(screen, point.z.toDouble())
            graphics.fill(x - 4, y - 4, x + 5, y + 5, 0xAA000000.toInt())
            graphics.fill(x - 3, y - 3, x + 4, y + 4, -570437274)
        }
    }

    fun updateAvailability(screen: Screen) {
        if (!XaeroMapAccess.isMapScreen(screen)) return
        val allowed = canCreate()
        if (!allowed) cancelSelection()
    }

    fun cancelSelection() { selecting = false; points.clear() }

    private fun namesButtonText(enabled: Boolean): Component = Component.translatable(
        if (enabled) "xaeroregions.button.names_on" else "xaeroregions.button.names_off",
    )

    private fun startSelection() {
        selecting = true
        points.clear()
        ClientCompat.message(Component.translatable("xaeroregions.message.selection_started"), true)
    }

    private fun finishSelection(screen: Screen) {
        val state = XaeroMapAccess.state(screen, lastMouseX, lastMouseY) ?: return
        val polygon = simplified(smoothClosedPath(points))
        if (polygon.size < 3) {
            ClientCompat.message(Component.translatable("xaeroregions.message.selection_need_points"), true)
            return
        }
        selecting = false
        points.clear()
        val now = System.currentTimeMillis()
        val playerId = Minecraft.getInstance().player?.uuid
        ClientCompat.setScreen(RegionEditScreen(
            screen,
            Region(UUID.randomUUID(), state.dimension, polygon, -1723166494, 0.45f, "Unnamed Region", null, RegionIconRef.DEFAULT, null, now, now, playerId, playerId),
            true,
        ))
    }

    private fun canCreate(): Boolean {
        val minecraft = Minecraft.getInstance()
        return ClientRegionStore.canCreateRegions && minecraft.player != null
    }

    private fun addScreenPoint(screen: Screen, mouseX: Double, mouseY: Double, force: Boolean) {
        val point = screenPoint(screen, mouseX, mouseY) ?: return
        val before = points.size
        addPoint(point, force)
        if (points.size != before || force) {
            ClientCompat.message(Component.translatable("xaeroregions.message.selection_point", points.size), true)
        }
    }

    private fun screenPoint(screen: Screen, mouseX: Double, mouseY: Double): BlockPoint? =
        XaeroMapAccess.state(screen, mouseX, mouseY)?.let { BlockPoint(it.screenToBlockX(mouseX, screen), it.screenToBlockZ(mouseY, screen)) }

    private fun editRegionAtCursor(screen: Screen, showMissingMessage: Boolean): Boolean {
        val point = screenPoint(screen, lastMouseX, lastMouseY)
        val dimension = XaeroMapAccess.state(screen, lastMouseX, lastMouseY)?.dimension
        if (point != null && dimension != null) {
            val selected = ClientRegionStore.allInDimension(dimension)
                .filter { ClientRegionStore.canManage(it, Minecraft.getInstance().player?.uuid) }
                .filter { RegionGeometry.pointInPolygon(point, it.vertices) }
                .minByOrNull { distanceTo(point, it.effectiveAnchor()) }
            if (selected != null) {
                cancelSelection()
                ClientCompat.setScreen(RegionEditScreen(screen, selected, false))
                return true
            }
        }
        if (showMissingMessage) {
            ClientCompat.message(Component.translatable("xaeroregions.message.no_region_at_cursor"), true)
        }
        return false
    }

    private fun distanceTo(a: BlockPoint, b: BlockPoint): Long {
        val dx = a.x.toLong() - b.x.toLong()
        val dz = a.z.toLong() - b.z.toLong()
        return dx * dx + dz * dz
    }

    private fun rememberMouse(mouseX: Double, mouseY: Double) { lastMouseX = mouseX; lastMouseY = mouseY }

    private fun addPoint(point: BlockPoint, force: Boolean) {
        val last = points.lastOrNull()
        if (last == null || force || abs(last.x - point.x) + abs(last.z - point.z) >= 2) points.add(point)
    }

    private fun simplified(source: List<BlockPoint>): List<BlockPoint> {
        val result = arrayListOf<BlockPoint>()
        source.forEach { if (result.lastOrNull() != it) result.add(it) }
        if (result.size > 1 && result.first() == result.last()) result.removeAt(result.lastIndex)
        return result
    }

    private fun smoothClosedPath(source: List<BlockPoint>): List<BlockPoint> {
        val controls = simplified(source)
        if (controls.size < 3) return controls
        val result = ArrayList<BlockPoint>(controls.size * 8)
        val samplesPerSegment = 8
        for (i in controls.indices) {
            val p0 = controls[(i - 1 + controls.size) % controls.size]
            val p1 = controls[i]
            val p2 = controls[(i + 1) % controls.size]
            val p3 = controls[(i + 2) % controls.size]
            repeat(samplesPerSegment) { sample ->
                val t = sample.toDouble() / samplesPerSegment
                val t2 = t * t
                val t3 = t2 * t
                result.add(BlockPoint(
                    (0.5 * (2.0 * p1.x + (-p0.x + p2.x) * t + (2.0 * p0.x - 5.0 * p1.x + 4.0 * p2.x - p3.x) * t2 + (-p0.x + 3.0 * p1.x - 3.0 * p2.x + p3.x) * t3)).roundToInt(),
                    (0.5 * (2.0 * p1.z + (-p0.z + p2.z) * t + (2.0 * p0.z - 5.0 * p1.z + 4.0 * p2.z - p3.z) * t2 + (-p0.z + 3.0 * p1.z - 3.0 * p2.z + p3.z) * t3)).roundToInt(),
                ))
            }
        }
        return simplified(result)
    }

    private fun drawPath(graphics: GuiGraphicsExtractor, state: MapScreenState, path: List<BlockPoint>, close: Boolean, color: Int) {
        if (path.size < 2) return
        val last = if (close) path.lastIndex else path.lastIndex - 1
        for (i in 0..last) {
            val a = path[i]
            val b = path[(i + 1) % path.size]
            val screen = Minecraft.getInstance().screen ?: return
            drawLine(graphics, state.worldToScreenX(screen, a.x.toDouble()), state.worldToScreenY(screen, a.z.toDouble()), state.worldToScreenX(screen, b.x.toDouble()), state.worldToScreenY(screen, b.z.toDouble()), color)
        }
    }

    private fun drawLine(graphics: GuiGraphicsExtractor, x1: Int, y1: Int, x2: Int, y2: Int, color: Int) {
        val dx = x2 - x1
        val dy = y2 - y1
        val steps = max(abs(dx), abs(dy)).coerceAtLeast(1)
        for (i in 0..steps) {
            val x = x1 + dx * i / steps
            val y = y1 + dy * i / steps
            graphics.fill(x - 1, y - 1, x + 2, y + 2, color)
        }
    }
}
