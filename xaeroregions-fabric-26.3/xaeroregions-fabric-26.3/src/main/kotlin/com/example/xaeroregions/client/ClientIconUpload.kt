package com.example.xaeroregions.client

import com.example.xaeroregions.common.icon.IconValidator
import com.example.xaeroregions.network.IconUploadPayload
import com.example.xaeroregions.network.RegionNetwork
import java.nio.file.Files
import java.util.UUID
import kotlin.io.path.name
import net.fabricmc.loader.api.FabricLoader
import net.minecraft.network.chat.Component

object ClientIconUpload {
    fun uploadNext(): UUID? {
        val folder = FabricLoader.getInstance().gameDir.resolve("xaeroregions").resolve("upload-icons")
        Files.createDirectories(folder)
        val candidate = Files.list(folder).use { stream ->
            stream.filter { Files.isRegularFile(it) && it.fileName.toString().endsWith(".png", ignoreCase = true) }
                .sorted()
                .findFirst()
                .orElse(null)
        }
        if (candidate == null) {
            ClientCompat.message(Component.translatable("xaeroregions.message.icon_folder"), false)
            return null
        }
        val bytes = Files.readAllBytes(candidate)
        val validation = IconValidator.validatePng(bytes)
        if (!validation.ok) {
            ClientCompat.message(Component.literal(validation.message), false)
            return null
        }
        val id = UUID.randomUUID()
        RegionNetwork.sendIconUpload(IconUploadPayload(id, candidate.name, bytes))
        ClientIconCache.putCustom(id, bytes)
        return id
    }
}
