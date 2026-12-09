package com.example.xaeroregions

import com.example.xaeroregions.network.RegionNetwork
import com.example.xaeroregions.server.RegionCommands
import com.example.xaeroregions.server.RegionServerEvents
import net.fabricmc.api.ModInitializer
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback
import net.fabricmc.loader.api.FabricLoader
import org.slf4j.Logger
import org.slf4j.LoggerFactory

class XaeroRegionsMod : ModInitializer {
    override fun onInitialize() {
        LOGGER.info("Loading Xaero Regions $VERSION")
        if (!FabricLoader.getInstance().isModLoaded("xaeroworldmap")) {
            LOGGER.warn("Xaero's World Map is not loaded. Server data and networking remain available, but map UI integration is disabled.")
        }
        RegionNetwork.registerPayloadTypes()
        RegionNetwork.registerServerReceivers()
        CommandRegistrationCallback.EVENT.register { dispatcher, _, _ -> RegionCommands.register(dispatcher) }
        RegionServerEvents.register()
    }

    companion object {
        const val MOD_ID = "xaeroregions"
        val VERSION: String
            get() = FabricLoader.getInstance().getModContainer(MOD_ID)
                .map { it.metadata.version.friendlyString }
                .orElse("unknown")
        val LOGGER: Logger = LoggerFactory.getLogger(MOD_ID)
    }
}
