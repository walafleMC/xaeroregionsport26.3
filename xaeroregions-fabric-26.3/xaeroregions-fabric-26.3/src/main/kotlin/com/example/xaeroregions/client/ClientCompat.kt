package com.example.xaeroregions.client

import com.example.xaeroregions.XaeroRegionsMod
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
    /** 26.2 docs: Minecraft.getInstance().gui.setScreen(...). */
    fun setScreen(screen: Screen?) = Minecraft.getInstance().gui.setScreen(screen)

    /** Minecraft#screen no longer exists as a field in 26.x. */
    fun currentScreen(): Screen? = Minecraft.getInstance().gui.screen()

    /**
     * Shows a short message to the player (action bar when [actionBar], otherwise chat).
     * Gui#setOverlayMessage and Gui#chat do not exist in 26.3, and the replacement names were not known when this
     * was written, so the right methods are looked up by shape at runtime. Failing to show a message never crashes.
     * TODO: replace with direct calls once the real names are confirmed (see the api-dump build artifact).
     */
    fun message(component: Component, actionBar: Boolean) {
        runCatching {
            val minecraft = Minecraft.getInstance()
            if (actionBar) showOverlay(minecraft, component) else showChat(minecraft, component)
        }.onFailure { XaeroRegionsMod.LOGGER.debug("Could not show client message", it) }
    }

    private fun showOverlay(minecraft: Minecraft, component: Component) {
        val gui = minecraft.gui
        val booleanType = java.lang.Boolean.TYPE
        val onGui = gui.javaClass.methods.firstOrNull {
            it.name.contains("verlay", ignoreCase = true) &&
                it.parameterCount == 2 && it.parameterTypes[0] == Component::class.java && it.parameterTypes[1] == booleanType
        }
        if (onGui != null) { onGui.invoke(gui, component, false); return }
        val onGuiSingle = gui.javaClass.methods.firstOrNull {
            it.name.contains("verlay", ignoreCase = true) && it.parameterCount == 1 && it.parameterTypes[0] == Component::class.java
        }
        if (onGuiSingle != null) { onGuiSingle.invoke(gui, component); return }
        val player = minecraft.player ?: return
        val onPlayer = player.javaClass.methods.firstOrNull {
            it.name.contains("verlay", ignoreCase = true) && it.parameterCount == 1 && it.parameterTypes[0] == Component::class.java
        }
        onPlayer?.invoke(player, component)
    }

    private fun showChat(minecraft: Minecraft, component: Component) {
        val gui = minecraft.gui
        val chatAccessor = gui.javaClass.methods.firstOrNull { it.parameterCount == 0 && it.returnType.simpleName == "ChatComponent" }
        val chat = chatAccessor?.invoke(gui)
        val addMessage = chat?.javaClass?.methods?.firstOrNull {
            it.name == "addMessage" && it.parameterCount == 1 && it.parameterTypes[0] == Component::class.java
        }
        if (chat != null && addMessage != null) { addMessage.invoke(chat, component); return }
        val player = minecraft.player ?: return
        player.javaClass.methods.firstOrNull {
            it.name == "sendSystemMessage" && it.parameterCount == 1 && it.parameterTypes[0] == Component::class.java
        }?.invoke(player, component)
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
