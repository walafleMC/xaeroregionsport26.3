package com.example.xaeroregions

import java.util.UUID
import net.minecraft.core.UUIDUtil
import net.minecraft.nbt.CompoundTag
import net.minecraft.nbt.ListTag
import net.minecraft.resources.Identifier
import net.minecraft.server.MinecraftServer
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.permissions.Permissions
import net.minecraft.world.level.Level

/**
 * Every Minecraft API call that is likely to differ between versions lives here, so that when the
 * 26.3 build reports an error it is usually fixed in this one file.
 *
 * PORT-CHECK markers below = written from the 26.1/26.2 documentation, not compiled against 26.3.
 */
object Compat {
    fun id(path: String): Identifier = Identifier.fromNamespaceAndPath(XaeroRegionsMod.MOD_ID, path)

    /** PORT-CHECK: ResourceKey#location() was renamed to identifier() together with ResourceLocation -> Identifier. */
    fun dimensionId(level: Level): String = level.dimension().identifier().toString()

    fun server(player: ServerPlayer): MinecraftServer = player.level().server!!

    fun playerName(player: ServerPlayer): String = player.name.string

    /**
     * PORT-CHECK: 1.21.11+ replaced hasPermissions(int) with PermissionSet.hasPermission(Permission).
     * Fails closed: unknown level -> only the owner level is accepted.
     */
    fun hasPermissionLevel(player: ServerPlayer, level: Int): Boolean {
        val permission = when (level.coerceIn(0, 4)) {
            0 -> return true
            1 -> Permissions.COMMANDS_MODERATOR
            2 -> Permissions.COMMANDS_GAMEMASTER
            3 -> Permissions.COMMANDS_ADMIN
            else -> Permissions.COMMANDS_OWNER
        }
        return player.permissions().hasPermission(permission)
    }

    // --- NBT: since 1.21.5 getters return Optional / take defaults, UUIDs go through UUIDUtil.CODEC.
    // UUIDUtil.CODEC reads/writes the same int-array form that putUUID() used in 1.21.1, so existing saves stay readable.

    fun CompoundTag.putUuid(key: String, value: UUID) { store(key, UUIDUtil.CODEC, value) }
    fun CompoundTag.uuidOrNull(key: String): UUID? = read(key, UUIDUtil.CODEC).orElse(null)
    fun CompoundTag.hasUuid(key: String): Boolean = uuidOrNull(key) != null

    fun CompoundTag.intOr(key: String, default: Int = 0): Int = getIntOr(key, default)
    fun CompoundTag.longOr(key: String, default: Long = 0L): Long = getLongOr(key, default)
    fun CompoundTag.floatOr(key: String, default: Float = 0f): Float = getFloatOr(key, default)
    fun CompoundTag.boolOr(key: String, default: Boolean = false): Boolean = getBooleanOr(key, default)
    fun CompoundTag.stringOr(key: String, default: String = ""): String = getStringOr(key, default)
    fun CompoundTag.listOrEmpty(key: String): ListTag = getListOrEmpty(key)
    fun ListTag.compoundAt(index: Int): CompoundTag = getCompoundOrEmpty(index)
}
