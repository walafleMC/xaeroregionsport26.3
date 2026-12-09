package com.example.xaeroregions.client

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component
import org.lwjgl.glfw.GLFW

/**
 * Client-side API calls that are most likely to differ in 26.3. One place to fix.
 * PORT-CHECK: names taken from the Fabric 26.1.2 / 26.2 docs (GuiGraphicsExtractor, Gui#setScreen).
 */
object ClientCompat {
    /** 26.2 docs: Minecraft.getInstance().gui.setScreen(...). On 26.1.x this was Minecraft#setScreen. */
    fun setScreen(screen: Screen?) = Minecraft.getInstance().gui.setScreen(screen)

    fun message(component: Component, actionBar: Boolean) {
        Minecraft.getInstance().player?.displayClientMessage(component, actionBar)
    }

    /** Read straight from GLFW so this does not depend on Screen.hasShiftDown() / key event plumbing. */
    fun shiftDown(): Boolean {
        val window = GLFW.glfwGetCurrentContext()
        if (window == 0L) return false
        return GLFW.glfwGetKey(window, GLFW.GLFW_KEY_LEFT_SHIFT) == GLFW.GLFW_PRESS ||
            GLFW.glfwGetKey(window, GLFW.GLFW_KEY_RIGHT_SHIFT) == GLFW.GLFW_PRESS
    }
}

// GuiGraphics#drawString -> GuiGraphicsExtractor#text, drawCenteredString has no direct equivalent used here.
fun GuiGraphicsExtractor.drawText(font: Font, text: String, x: Int, y: Int, color: Int, shadow: Boolean) =
    text(font, text, x, y, color, shadow)

fun GuiGraphicsExtractor.drawText(font: Font, text: Component, x: Int, y: Int, color: Int, shadow: Boolean) =
    text(font, text, x, y, color, shadow)

fun GuiGraphicsExtractor.drawCentered(font: Font, text: Component, centerX: Int, y: Int, color: Int) =
    text(font, text, centerX - font.width(text) / 2, y, color, true)

fun GuiGraphicsExtractor.drawCentered(font: Font, text: String, centerX: Int, y: Int, color: Int) =
    text(font, text, centerX - font.width(text) / 2, y, color, true)
