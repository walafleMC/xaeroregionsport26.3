package com.example.xaeroregions.client.mixin

import com.example.xaeroregions.client.RegionToolController
import net.minecraft.client.gui.screens.Screen
import net.minecraft.client.input.MouseButtonEvent
import org.spongepowered.asm.mixin.Mixin
import org.spongepowered.asm.mixin.injection.At
import org.spongepowered.asm.mixin.injection.Inject
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable

/**
 * Click, release, key, render and removal handling moved to Fabric's per-screen events (see ClientEvents).
 * Fabric has no mouse-drag screen event, so this mixin only swallows drags while a region is being drawn,
 * which stops Xaero's map from panning under the cursor.
 *
 * PORT-CHECK: the target method must exist on xaero.map.gui.GuiMap in World Map 1.46 for 26.3. The config has
 * defaultRequire = 0, so if it does not, the mixin is silently skipped (map panning during drawing is the only loss).
 */
@Mixin(targets = ["xaero.map.gui.GuiMap"], remap = false)
abstract class GuiMapMixin {
    @Inject(method = ["mouseDragged"], at = [At("HEAD")], cancellable = true)
    private fun xaeroregionsOnMouseDragged(event: MouseButtonEvent, dragX: Double, dragY: Double, callback: CallbackInfoReturnable<Boolean>) {
        if (RegionToolController.onMouseDragged(this as Screen, event.button(), event.x(), event.y())) callback.returnValue = true
    }
}
