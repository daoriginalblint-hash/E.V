package com.ev

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color

/**
 * Color palette used by both the settings screen and the overlay drawn over other apps.
 * Every theme keeps the overlay's status strip dark enough to read on top of any app.
 */
class Theme(
    val id: String,
    val name: String,
    val dark: Boolean,
    val bg: Int,
    val card: Int,
    val field: Int,
    val text: Int,
    val muted: Int,
    val accent: Int,
    val onAccent: Int,
    val success: Int,
    val warn: Int,
    val outline: Int,
    val stripBg: Int,
    val stripText: Int,
    val stripMuted: Int,
    val stripAccent: Int,
    val yesBg: Int,
    val yesText: Int,
    val noBg: Int,
    val noText: Int,
    val pointer: Int,
    val highlight: Int,
)

object Themes {
    const val SYSTEM = "system"

    val ALL = listOf(
        Theme(
            "midnight", "Midnight", true,
            bg = 0xFF0B0F14.toInt(), card = 0xFF151C25.toInt(), field = 0xFF1E2835.toInt(),
            text = 0xFFF8FAFC.toInt(), muted = 0xFF94A3B8.toInt(),
            accent = 0xFF22D3EE.toInt(), onAccent = 0xFF071017.toInt(),
            success = 0xFFA3E635.toInt(), warn = 0xFFFACC15.toInt(), outline = 0xFF2A384A.toInt(),
            stripBg = 0x730B0F14.toInt(), stripText = Color.WHITE, stripMuted = 0xFFB6C3D4.toInt(), stripAccent = 0xFF22D3EE.toInt(),
            yesBg = 0xFFA3E635.toInt(), yesText = 0xFF0B0F14.toInt(), noBg = 0xFF334155.toInt(), noText = Color.WHITE,
            pointer = 0xFF22D3EE.toInt(), highlight = 0xFFA3E635.toInt(),
        ),
        Theme(
            "daylight", "Daylight", false,
            bg = 0xFFF3F6FA.toInt(), card = 0xFFFFFFFF.toInt(), field = 0xFFEBF1F7.toInt(),
            text = 0xFF0F172A.toInt(), muted = 0xFF64748B.toInt(),
            accent = 0xFF0284C7.toInt(), onAccent = Color.WHITE,
            success = 0xFF15803D.toInt(), warn = 0xFFB45309.toInt(), outline = 0xFFD8E2EE.toInt(),
            stripBg = 0xE60F172A.toInt(), stripText = Color.WHITE, stripMuted = 0xFFCBD5E1.toInt(), stripAccent = 0xFF38BDF8.toInt(),
            yesBg = 0xFF16A34A.toInt(), yesText = Color.WHITE, noBg = 0xFF475569.toInt(), noText = Color.WHITE,
            pointer = 0xFF0284C7.toInt(), highlight = 0xFF16A34A.toInt(),
        ),
        Theme(
            "black", "Pure black", true,
            bg = Color.BLACK, card = 0xFF101012.toInt(), field = 0xFF1B1B1F.toInt(),
            text = 0xFFFAFAFA.toInt(), muted = 0xFFA1A1AA.toInt(),
            accent = 0xFF00E5FF.toInt(), onAccent = Color.BLACK,
            success = 0xFFA3E635.toInt(), warn = 0xFFFACC15.toInt(), outline = 0xFF2C2C32.toInt(),
            stripBg = 0x99000000.toInt(), stripText = Color.WHITE, stripMuted = 0xFFC4C4CC.toInt(), stripAccent = 0xFF00E5FF.toInt(),
            yesBg = 0xFFA3E635.toInt(), yesText = Color.BLACK, noBg = 0xFF27272A.toInt(), noText = Color.WHITE,
            pointer = 0xFF00E5FF.toInt(), highlight = 0xFFA3E635.toInt(),
        ),
        Theme(
            "sunset", "Sunset", true,
            bg = 0xFF1A1014.toInt(), card = 0xFF2A1A20.toInt(), field = 0xFF38232B.toInt(),
            text = 0xFFFFF5F0.toInt(), muted = 0xFFD6A9A8.toInt(),
            accent = 0xFFFB923C.toInt(), onAccent = 0xFF1A1014.toInt(),
            success = 0xFF4ADE80.toInt(), warn = 0xFFFBBF24.toInt(), outline = 0xFF4C3039.toInt(),
            stripBg = 0x991A1014.toInt(), stripText = 0xFFFFF5F0.toInt(), stripMuted = 0xFFE4BCB8.toInt(), stripAccent = 0xFFFB923C.toInt(),
            yesBg = 0xFFFB923C.toInt(), yesText = 0xFF1A1014.toInt(), noBg = 0xFF4C3039.toInt(), noText = 0xFFFFF5F0.toInt(),
            pointer = 0xFFFB923C.toInt(), highlight = 0xFF4ADE80.toInt(),
        ),
        Theme(
            "forest", "Forest", true,
            bg = 0xFF0B1510.toInt(), card = 0xFF13241B.toInt(), field = 0xFF1C3226.toInt(),
            text = 0xFFF0FDF4.toInt(), muted = 0xFF9BC4AC.toInt(),
            accent = 0xFF34D399.toInt(), onAccent = 0xFF052E16.toInt(),
            success = 0xFFA3E635.toInt(), warn = 0xFFFBBF24.toInt(), outline = 0xFF274A38.toInt(),
            stripBg = 0x990B1510.toInt(), stripText = 0xFFF0FDF4.toInt(), stripMuted = 0xFFB9D8C4.toInt(), stripAccent = 0xFF34D399.toInt(),
            yesBg = 0xFF34D399.toInt(), yesText = 0xFF052E16.toInt(), noBg = 0xFF274A38.toInt(), noText = 0xFFF0FDF4.toInt(),
            pointer = 0xFF34D399.toInt(), highlight = 0xFFA3E635.toInt(),
        ),
        Theme(
            "lavender", "Lavender", true,
            bg = 0xFF120E1B.toInt(), card = 0xFF1E1830.toInt(), field = 0xFF29213E.toInt(),
            text = 0xFFF5F3FF.toInt(), muted = 0xFFB4A8D6.toInt(),
            accent = 0xFFC084FC.toInt(), onAccent = 0xFF1E1033.toInt(),
            success = 0xFF6EE7B7.toInt(), warn = 0xFFFCD34D.toInt(), outline = 0xFF3B2F57.toInt(),
            stripBg = 0x99120E1B.toInt(), stripText = 0xFFF5F3FF.toInt(), stripMuted = 0xFFCEC3E8.toInt(), stripAccent = 0xFFC084FC.toInt(),
            yesBg = 0xFFC084FC.toInt(), yesText = 0xFF1E1033.toInt(), noBg = 0xFF3B2F57.toInt(), noText = 0xFFF5F3FF.toInt(),
            pointer = 0xFFC084FC.toInt(), highlight = 0xFF6EE7B7.toInt(),
        ),
        Theme(
            "ocean", "Ocean", true,
            bg = 0xFF061422.toInt(), card = 0xFF0E2237.toInt(), field = 0xFF142E48.toInt(),
            text = 0xFFF0F9FF.toInt(), muted = 0xFF93B8D4.toInt(),
            accent = 0xFF38BDF8.toInt(), onAccent = 0xFF06263D.toInt(),
            success = 0xFF34D399.toInt(), warn = 0xFFFBBF24.toInt(), outline = 0xFF1E3E5C.toInt(),
            stripBg = 0x99061422.toInt(), stripText = 0xFFF0F9FF.toInt(), stripMuted = 0xFFB6D4E8.toInt(), stripAccent = 0xFF38BDF8.toInt(),
            yesBg = 0xFF38BDF8.toInt(), yesText = 0xFF06263D.toInt(), noBg = 0xFF1E3E5C.toInt(), noText = 0xFFF0F9FF.toInt(),
            pointer = 0xFF38BDF8.toInt(), highlight = 0xFF34D399.toInt(),
        ),
    )

    /** Names shown in the picker; "System (auto)" follows the phone's light/dark setting. */
    val NAMES = listOf(SYSTEM to "System (auto)") + ALL.map { it.id to it.name }

    @Volatile private var current: Theme = ALL[0]

    fun byId(id: String): Theme = ALL.firstOrNull { it.id == id } ?: ALL[0]

    fun resolve(ctx: Context): Theme {
        val id = Config(ctx).theme
        if (id != SYSTEM) return byId(id)
        val night = ctx.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        return byId(if (night) "midnight" else "daylight")
    }

    fun load(ctx: Context) { current = resolve(ctx) }
    fun current(): Theme = current
    fun select(ctx: Context, id: String) { Config(ctx).theme = id; load(ctx) }
}
