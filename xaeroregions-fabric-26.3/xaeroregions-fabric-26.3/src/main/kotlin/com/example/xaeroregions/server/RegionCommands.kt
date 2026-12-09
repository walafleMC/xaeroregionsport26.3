package com.example.xaeroregions.server

import com.example.xaeroregions.Compat
import com.example.xaeroregions.common.region.PredefinedPointIcons
import com.example.xaeroregions.common.region.Region
import com.example.xaeroregions.common.region.RegionPointMarker
import com.example.xaeroregions.common.region.RegionPointMode
import com.example.xaeroregions.network.RegionNetwork
import com.mojang.brigadier.CommandDispatcher
import com.mojang.brigadier.arguments.StringArgumentType
import com.mojang.brigadier.context.CommandContext
import com.mojang.brigadier.exceptions.SimpleCommandExceptionType
import com.mojang.brigadier.suggestion.Suggestions
import com.mojang.brigadier.suggestion.SuggestionsBuilder
import java.util.Locale
import java.util.UUID
import java.util.concurrent.CompletableFuture
import net.minecraft.commands.CommandSourceStack
import net.minecraft.commands.Commands
import net.minecraft.commands.SharedSuggestionProvider
import net.minecraft.commands.arguments.EntityArgument
import net.minecraft.commands.arguments.coordinates.BlockPosArgument
import net.minecraft.network.chat.Component
import net.minecraft.server.level.ServerPlayer

object RegionCommands {
    private val MUTATION_DENIED = SimpleCommandExceptionType(Component.literal("You do not meet this server's permission requirements for /region commands."))
    private val INVALID_MODE = SimpleCommandExceptionType(Component.literal("Mode must be waitenter or waitcommand."))
    private val INVALID_ICON = SimpleCommandExceptionType(Component.literal("Unknown point icon. Use command suggestions for valid icon names."))
    private val REGION_NOT_FOUND = SimpleCommandExceptionType(Component.literal("Region not found. Use command suggestions or paste the region UUID."))
    private val REGION_AMBIGUOUS = SimpleCommandExceptionType(Component.literal("Several regions match this name. Choose the suggested entry with the short UUID suffix."))
    private val SHORT_UUID_PATTERN = Regex("^(.+)\\s+\\(([0-9a-fA-F]{8})\\)$")

    fun register(dispatcher: CommandDispatcher<CommandSourceStack>) {
        dispatcher.register(
            Commands.literal("region")
                .requires(::canAdminister)
                .then(
                    Commands.literal("createpoint")
                        .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("mode", StringArgumentType.word())
                                .suggests { _, builder -> SharedSuggestionProvider.suggest(RegionPointMode.SUGGESTIONS, builder) }
                                .then(Commands.argument("iconname", StringArgumentType.word())
                                    .suggests { _, builder -> SharedSuggestionProvider.suggest(PredefinedPointIcons.IDS, builder) }
                                    .then(Commands.argument("label", StringArgumentType.string())
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(::createPoint))))))
                )
                .then(
                    Commands.literal("delpoint")
                        .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("pos", BlockPosArgument.blockPos()).executes(::deletePoint)))
                )
                .then(
                    Commands.literal("hide")
                        .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("region", StringArgumentType.greedyString())
                                .suggests { context, builder -> suggestRegions(context, builder, false) }
                                .executes(::hideRegion)))
                )
                .then(
                    Commands.literal("visible")
                        .then(Commands.argument("player", EntityArgument.player())
                            .then(Commands.argument("region", StringArgumentType.greedyString())
                                .suggests { context, builder -> suggestRegions(context, builder, true) }
                                .executes(::showRegion)))
                )
        )
    }

    private fun createPoint(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        val actor = authorizedPlayer(source)
        val target = EntityArgument.getPlayer(context, "player")
        val mode = RegionPointMode.parse(StringArgumentType.getString(context, "mode")) ?: throw INVALID_MODE.create()
        val icon = PredefinedPointIcons.normalize(StringArgumentType.getString(context, "iconname")) ?: throw INVALID_ICON.create()
        val label = StringArgumentType.getString(context, "label")
        val pos = BlockPosArgument.getBlockPos(context, "pos")
        val point = RegionPointMarker(
            UUID.randomUUID(), target.uuid, Compat.playerName(target), Compat.dimensionId(source.level),
            pos.x, pos.y, pos.z, mode, icon, label, System.currentTimeMillis(), actor.uuid
        ).sanitized()
        RegionSavedData.get(source.server).upsertPoint(point)
        RegionNetwork.sendPointUpsert(target, point)
        source.sendSuccess({ Component.literal("Created ${point.mode.id} point '${point.displayLabel()}' for ${Compat.playerName(target)} at ${point.x} ${point.y} ${point.z}.") }, true)
        return 1
    }

    private fun deletePoint(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        authorizedPlayer(source)
        val target = EntityArgument.getPlayer(context, "player")
        val pos = BlockPosArgument.getBlockPos(context, "pos")
        val removed = RegionSavedData.get(source.server).deletePointsAt(
            target.uuid, Compat.dimensionId(source.level), pos.x, pos.y, pos.z
        )
        removed.forEach { RegionNetwork.sendPointDelete(target, it.id) }
        source.sendSuccess({
            Component.literal(if (removed.isEmpty())
                "No point for ${Compat.playerName(target)} at ${pos.x} ${pos.y} ${pos.z}."
            else "Deleted ${removed.size} point(s) for ${Compat.playerName(target)} at ${pos.x} ${pos.y} ${pos.z}.")
        }, true)
        return 1
    }

    private fun hideRegion(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        authorizedPlayer(source)
        val target = EntityArgument.getPlayer(context, "player")
        val data = RegionSavedData.get(source.server)
        val region = resolveRegion(data, StringArgumentType.getString(context, "region"))
        val changed = data.hideRegionFor(target.uuid, region.id)
        RegionNetwork.sendRegionDeleteToPlayer(target, region.id)
        source.sendSuccess({ Component.literal(if (changed)
            "Region '${region.displayName()}' is now hidden for ${Compat.playerName(target)}."
        else "Region '${region.displayName()}' was already hidden for ${Compat.playerName(target)}.") }, true)
        return 1
    }

    private fun showRegion(context: CommandContext<CommandSourceStack>): Int {
        val source = context.source
        authorizedPlayer(source)
        val target = EntityArgument.getPlayer(context, "player")
        val data = RegionSavedData.get(source.server)
        val region = resolveRegion(data, StringArgumentType.getString(context, "region"))
        val changed = data.showRegionFor(target.uuid, region.id)
        RegionNetwork.sendRegionUpsertToPlayer(target, region)
        source.sendSuccess({ Component.literal(if (changed)
            "Region '${region.displayName()}' is now visible for ${Compat.playerName(target)}."
        else "Region '${region.displayName()}' was already visible for ${Compat.playerName(target)}.") }, true)
        return 1
    }

    private fun suggestRegions(
        context: CommandContext<CommandSourceStack>, builder: SuggestionsBuilder, hiddenOnly: Boolean
    ): CompletableFuture<Suggestions> {
        val data = RegionSavedData.get(context.source.server)
        val targetId = runCatching { EntityArgument.getPlayer(context, "player").uuid }.getOrNull()
        val suggestions = data.allRegions().asSequence()
            .filter { targetId == null || data.isRegionHiddenFor(targetId, it.id) == hiddenOnly }
            .flatMap { sequenceOf(regionSuggestion(it), it.id.toString()) }
            .distinct().toList()
        return SharedSuggestionProvider.suggest(suggestions, builder)
    }

    private fun resolveRegion(data: RegionSavedData, rawInput: String): Region {
        val input = rawInput.trim().trim('"')
        if (input.isBlank()) throw REGION_NOT_FOUND.create()
        runCatching { UUID.fromString(input) }.getOrNull()?.let { data.region(it)?.let { region -> return region } }
        SHORT_UUID_PATTERN.matchEntire(input)?.let { match ->
            val name = match.groupValues[1].trim()
            val shortId = match.groupValues[2].lowercase(Locale.ROOT)
            return singleRegion(data.allRegions().filter {
                it.displayName().equals(name, true) && it.id.toString().lowercase(Locale.ROOT).startsWith(shortId)
            })
        }
        if (input.length >= 8) {
            val shortId = input.lowercase(Locale.ROOT)
            val matches = data.allRegions().filter { it.id.toString().lowercase(Locale.ROOT).startsWith(shortId) }
            if (matches.isNotEmpty()) return singleRegion(matches)
        }
        return singleRegion(data.allRegions().filter { it.displayName().equals(input, true) })
    }

    private fun singleRegion(matches: List<Region>): Region = when (matches.size) {
        1 -> matches.single()
        0 -> throw REGION_NOT_FOUND.create()
        else -> throw REGION_AMBIGUOUS.create()
    }

    private fun regionSuggestion(region: Region): String = "${region.displayName()} (${region.id.toString().take(8)})"
    private fun canAdminister(source: CommandSourceStack): Boolean = (source.entity as? ServerPlayer)?.let(RegionPermissions::canAdminister) == true
    private fun authorizedPlayer(source: CommandSourceStack): ServerPlayer =
        (source.entity as? ServerPlayer)?.takeIf(RegionPermissions::canAdminister) ?: throw MUTATION_DENIED.create()
}
