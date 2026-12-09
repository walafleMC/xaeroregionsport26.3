package com.example.xaeroregions.client

import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenKeyboardEvents
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents
import net.minecraft.client.gui.screens.Screen

/**
 * Fabric replacement for the NeoForge ScreenEvent.* listeners.
 *
 * Fabric registers per-screen events inside ScreenEvents.AFTER_INIT, so everything below is attached only
 * to Xaero's map screen. Mouse/key handlers return true from "allow" events to let the vanilla handling
 * continue, so the controller's "handled" result is inverted.
 *
 * PORT-CHECK: since 1.21.9 mouse and key events carry MouseButtonEvent / KeyEvent objects. If the Fabric API
 * for 26.3 still passes raw doubles/ints, adapt only the lambdas in [attach].
 */
object ClientEvents {
    fun register() {
        ScreenEvents.AFTER_INIT.register { _, screen, _, _ ->
            if (XaeroMapAccess.isMapScreen(screen)) attach(screen)
        }
        ClientTickEvents.END_CLIENT_TICK.register { RegionTitleController.onClientTick() }
    }

    private fun attach(screen: Screen) {
        RegionToolController.onInit(screen)

        ScreenEvents.afterExtract(screen).register { s, graphics, mouseX, mouseY, delta ->
            RegionToolController.updateAvailability(s)
            val state = XaeroMapAccess.state(s, mouseX.toDouble(), mouseY.toDouble()) ?: return@register
            RegionOverlayRenderer.render(s, graphics, state, delta)
            RegionToolController.renderButtons(s, graphics, mouseX.toDouble(), mouseY.toDouble())
        }

        ScreenMouseEvents.allowMouseClick(screen).register { s, event ->
            ClientCompat.shiftHeld = event.hasShiftDown()
            !RegionToolController.onMousePressed(s, event.button(), event.x(), event.y())
        }
        ScreenMouseEvents.allowMouseRelease(screen).register { s, event ->
            !RegionToolController.onMouseReleased(s, event.button(), event.x(), event.y())
        }
        ScreenKeyboardEvents.allowKeyPress(screen).register { s, event ->
            ClientCompat.shiftHeld = event.hasShiftDown()
            !RegionToolController.onKeyPressed(s, event.key())
        }
        ScreenEvents.remove(screen).register { RegionToolController.cancelSelection() }
    }
}
