package com.example.xaeroregions.common.icon

import java.io.ByteArrayInputStream
import javax.imageio.ImageIO

data class IconValidationResult(val ok: Boolean, val message: String, val width: Int = 0, val height: Int = 0)

object IconValidator {
    const val MAX_ICON_BYTES = 65_536
    const val MAX_ICON_SIDE = 64

    fun validatePng(bytes: ByteArray): IconValidationResult {
        if (bytes.isEmpty()) return IconValidationResult(false, "Icon is empty.")
        if (bytes.size > MAX_ICON_BYTES) return IconValidationResult(false, "Icon exceeds 65536 bytes.")
        val pngMagic = byteArrayOf(0x89.toByte(), 80, 78, 71, 13, 10, 26, 10)
        if (bytes.size < pngMagic.size || pngMagic.indices.any { bytes[it] != pngMagic[it] }) {
            return IconValidationResult(false, "Icon must be a PNG file.")
        }
        val image = runCatching { ImageIO.read(ByteArrayInputStream(bytes)) }.getOrNull()
            ?: return IconValidationResult(false, "Icon PNG could not be decoded.")
        if (image.width <= 0 || image.height <= 0) return IconValidationResult(false, "Icon has invalid dimensions.")
        if (image.width > MAX_ICON_SIDE || image.height > MAX_ICON_SIDE) {
            return IconValidationResult(false, "Icon must be at most 64x64.", image.width, image.height)
        }
        return IconValidationResult(true, "OK", image.width, image.height)
    }
}
