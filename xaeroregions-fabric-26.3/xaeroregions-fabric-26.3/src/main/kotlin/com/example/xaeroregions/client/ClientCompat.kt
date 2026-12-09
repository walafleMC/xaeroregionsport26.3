package com.example.xaeroregions.client

import net.minecraft.client.Minecraft
import net.minecraft.client.gui.Font
import net.minecraft.client.gui.GuiGraphicsExtractor
import net.minecraft.client.gui.screens.Screen
import net.minecraft.network.chat.Component

/**
 * Client-side API calls that are most likely to differ in 26.3. One place to fix.
 * PORT-CHECK: names taken from the Fabric 26.1.2 / 26.2 docs (GuiGraphicsExtractor, Gui#setScreen).
 */
object ClientCompat {
    /** 26.2 docs: Minecraft.getInstance().gui.setScreen(...). On 26.1.x this was Minecraft#setScreen. */
    fun setScreen(screen: Screen?) = Minecraft.getInstance().gui.setScreen(screen)

    /** Minecraft#screen no longer exists as a field in 26.x. */
    fun currentScreen(): Screen? = Minecraft.getInstance().gui.screen()

    /** Player#displayClientMessage is gone: action bar goes through Gui, chat through the chat component. */
    fun message(component: Component, actionBar: Boolean) {
        val gui = Minecraft.getInstance().gui
        if (actionBar) gui.setOverlayMessage(component, false) else gui.chat.addMessage(component)
    }

    /** Updated from every mouse/key event the map screen receives (LWJGL is not on the compile classpath). */
    @Volatile
    var shiftHeld: Boolean = false

    fun shiftDown(): Boolean = shiftHeld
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
