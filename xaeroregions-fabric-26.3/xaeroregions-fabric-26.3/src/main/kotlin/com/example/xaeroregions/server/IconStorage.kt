package com.example.xaeroregions.server

import com.example.xaeroregions.XaeroRegionsMod
import com.example.xaeroregions.common.icon.IconValidator
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.util.UUID
import net.minecraft.server.MinecraftServer
import net.minecraft.world.level.storage.LevelResource

object IconStorage {
    fun save(server: MinecraftServer, iconId: UUID, originalName: String, bytes: ByteArray): Result<String> {
        val validation = IconValidator.validatePng(bytes)
        if (!validation.ok) return Result.failure(IllegalArgumentException(validation.message))
        return runCatching {
            val dir = iconDir(server)
            Files.createDirectories(dir)
            val sanitized = sanitizeName(originalName)
            val name = sanitized.ifBlank { "$iconId.png" }
            val file = dir.resolve("$iconId.png").normalize()
            require(file.startsWith(dir)) { "Icon path escaped storage directory." }
            Files.write(file, bytes, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)
            name
        }.onFailure { XaeroRegionsMod.LOGGER.warn("Failed to save custom Xaero region icon $iconId", it) }
    }

    fun load(server: MinecraftServer, iconId: UUID): ByteArray? {
        val dir = iconDir(server)
        val file = dir.resolve("$iconId.png").normalize()
        if (!file.startsWith(dir) || !Files.isRegularFile(file)) return null
        return runCatching { Files.readAllBytes(file) }.getOrNull()
    }

    private fun iconDir(server: MinecraftServer): Path =
        server.getWorldPath(LevelResource.ROOT).resolve("data").resolve("xaeroregions").resolve("icons").normalize()

    private fun sanitizeName(name: String): String =
        name.substringAfterLast('/').substringAfterLast('\\').replace(Regex("[^A-Za-z0-9._-]"), "_").take(96)
}
