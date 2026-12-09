package com.example.xaeroregions.client

import com.example.xaeroregions.common.region.PredefinedPointIcons
import com.example.xaeroregions.common.region.RegionIconKind
import com.example.xaeroregions.common.region.RegionIconRef
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.util.UUID
import javax.imageio.ImageIO

object ClientIconCache {
    private val custom = hashMapOf<UUID, PixelIcon>()

    fun putCustom(id: UUID, bytes: ByteArray) {
        val image = ImageIO.read(ByteArrayInputStream(bytes)) ?: return
        custom[id] = image.toPixelIcon()
    }

    fun hasCustom(id: UUID): Boolean = custom.containsKey(id)

    fun icon(ref: RegionIconRef): PixelIcon =
        if (ref.kind == RegionIconKind.CUSTOM) ref.customIdOrNull()?.let(custom::get) ?: predefined("pin")
        else predefined(ref.id)

    fun predefinedIds(): List<String> = PredefinedPointIcons.IDS

    private fun predefined(id: String): PixelIcon = when (id) {
        "point", "pin" -> pattern("...RR...", "..RRRR..", ".RRRRRR.", ".RRRRRR.", "..RRRR..", "...RR...", "...RR...", "...RR...")
        "town" -> pattern("..BBBB..", ".BBBBBB.", "BBYBBYBB", "BBBBBBBB", "BBYYYYBB", "BBYBBYBB", "BBYBBYBB", "BBBBBBBB")
        "dungeon" -> pattern("RRRRRRRR", "R......R", "R.RRRR.R", "R.R..R.R", "R.R..R.R", "R.RRRR.R", "R......R", "RRRRRRRR")
        "resource" -> pattern("...GG...", "..GGGG..", ".GGWWGG.", "GGWWWWGG", "GGWWWWGG", ".GGWWGG.", "..GGGG..", "...GG...")
        "farm" -> pattern("GGGGGGGG", "GYYGYYGG", "GYYGYYGG", "GGGGGGGG", "GYYGYYGG", "GYYGYYGG", "GGGGGGGG", "........")
        "home" -> pattern("...RR...", "..RRRR..", ".RBBBBR.", "RRBBBBRR", "..BYYB..", "..BYYB..", "..BBBB..", "........")
        "mine" -> pattern("DDDDDDDD", "D......D", ".D.WW.D.", "..DWWD..", "..DWWD..", ".D.WW.D.", "D......D", "DDDDDDDD")
        "cave" -> pattern("..DDDD..", ".DDDDDD.", "DD....DD", "D......D", "D......D", "DD....DD", ".DDDDDD.", "..DDDD..")
        "portal" -> pattern("..PPPP..", ".PCCCCP.", "PCCPPCCP", "PCPCCPCP", "PCPCCPCP", "PCCPPCCP", ".PCCCCP.", "..PPPP..")
        "danger" -> pattern("...Y....", "..YYY...", ".YYRYY..", "YYRRRYY.", "YYRRRYY.", ".YYRYY..", "..YYY...", "...Y....")
        "shop" -> pattern("RRYYRRYY", "RRYYRRYY", "BBBBBBBB", "B......B", "B..YY..B", "B..YY..B", "BBBBBBBB", "........")
        "castle" -> pattern("D.D..D.D", "DDDDDDDD", "D.DDDD.D", "D.DDDD.D", "D.DYYD.D", "D.DYYD.D", "DDDDDDDD", "........")
        "tree" -> pattern("...GG...", "..GGGG..", ".GGGGGG.", "GGGGGGGG", "..GGGG..", "...YY...", "...YY...", "..YYYY..")
        "water" -> pattern("........", "...BB...", "..BBBB..", ".BBBBBB.", "BBBBBBBB", ".BBBBBB.", "..BBBB..", "........")
        "quest" -> pattern("..YYYY..", ".YY..YY.", "....YY..", "...YY...", "...YY...", "........", "...YY...", "...YY...")
        else -> pattern("...RR...", "..RRRR..", ".RRRRRR.", ".RRRRRR.", "..RRRR..", "...RR...", "...RR...", "...RR...")
    }

    private fun BufferedImage.toPixelIcon(): PixelIcon {
        val pixels = IntArray(width * height)
        getRGB(0, 0, width, height, pixels, 0, width)
        return PixelIcon(width, height, pixels)
    }

    private fun pattern(vararg rows: String): PixelIcon {
        val palette = mapOf(
            'R' to -46518, 'B' to -11890462, 'Y' to -11930, 'G' to -10502294,
            'W' to -1641217, 'P' to -6595099, 'C' to -11673089, 'D' to -10721680, '.' to 0,
        )
        val width = rows.maxOf(String::length)
        val pixels = IntArray(width * rows.size)
        for (z in rows.indices) for (x in 0 until width) {
            pixels[z * width + x] = palette[rows[z].getOrElse(x) { '.' }] ?: 0
        }
        return PixelIcon(width, rows.size, pixels)
    }
}
