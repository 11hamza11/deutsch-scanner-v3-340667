package com.cortex.deutschscanner.util

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

data class GlassTheme(
    val id: String,
    val nameAr: String,
    val nameDe: String,
    val bgColors: IntArray,
    val accentStart: Int,
    val accentEnd: Int,
    val glassStart: Int,
    val glassEnd: Int,
    val glassStroke: Int,
    val sheetStart: Int,
    val sheetEnd: Int
)

object ThemeEngine {

    val themes: List<GlassTheme> = listOf(
        GlassTheme(
            id = "obsidian_gold",
            nameAr = "السبج والذهب الملكي",
            nameDe = "Obsidian & Royal Gold",
            bgColors = intArrayOf(Color.parseColor("#050814"), Color.parseColor("#0E1630"), Color.parseColor("#18122B")),
            accentStart = Color.parseColor("#D4AF37"),
            accentEnd = Color.parseColor("#FDE047"),
            glassStart = Color.parseColor("#24FFFFFF"),
            glassEnd = Color.parseColor("#0DFFFFFF"),
            glassStroke = Color.parseColor("#45D4AF37"),
            sheetStart = Color.parseColor("#F20B1224"),
            sheetEnd = Color.parseColor("#F7060914")
        ),
        GlassTheme(
            id = "aurora_teal",
            nameAr = "الشفق القطبي",
            nameDe = "Aurora Borealis",
            bgColors = intArrayOf(Color.parseColor("#03151E"), Color.parseColor("#0A3446"), Color.parseColor("#1A1742")),
            accentStart = Color.parseColor("#14B8A6"),
            accentEnd = Color.parseColor("#38BDF8"),
            glassStart = Color.parseColor("#26E0F2FE"),
            glassEnd = Color.parseColor("#0CFFFFFF"),
            glassStroke = Color.parseColor("#4D2DD4BF"),
            sheetStart = Color.parseColor("#F2072230"),
            sheetEnd = Color.parseColor("#F704121C")
        ),
        GlassTheme(
            id = "rose_nebula",
            nameAr = "سديم الكوارتز الوردي",
            nameDe = "Rose Quartz Nebula",
            bgColors = intArrayOf(Color.parseColor("#150724"), Color.parseColor("#351042"), Color.parseColor("#0E1428")),
            accentStart = Color.parseColor("#EC4899"),
            accentEnd = Color.parseColor("#F9A8D4"),
            glassStart = Color.parseColor("#24FCE7F3"),
            glassEnd = Color.parseColor("#0DFFFFFF"),
            glassStroke = Color.parseColor("#4DF472B6"),
            sheetStart = Color.parseColor("#F2220B32"),
            sheetEnd = Color.parseColor("#F70F061B")
        ),
        GlassTheme(
            id = "sapphire_ice",
            nameAr = "محيط الياقوت الأزرق",
            nameDe = "Sapphire Ocean",
            bgColors = intArrayOf(Color.parseColor("#030B1C"), Color.parseColor("#0A2249"), Color.parseColor("#12396B")),
            accentStart = Color.parseColor("#3B82F6"),
            accentEnd = Color.parseColor("#7DD3FC"),
            glassStart = Color.parseColor("#26DBEAFE"),
            glassEnd = Color.parseColor("#0DFFFFFF"),
            glassStroke = Color.parseColor("#4D38BDF8"),
            sheetStart = Color.parseColor("#F2081B38"),
            sheetEnd = Color.parseColor("#F7030D1E")
        ),
        GlassTheme(
            id = "emerald_velvet",
            nameAr = "الزمرد المخملي",
            nameDe = "Emerald Velvet",
            bgColors = intArrayOf(Color.parseColor("#031510"), Color.parseColor("#093025"), Color.parseColor("#0B1A2E")),
            accentStart = Color.parseColor("#10B981"),
            accentEnd = Color.parseColor("#6EE7B7"),
            glassStart = Color.parseColor("#24D1FAE5"),
            glassEnd = Color.parseColor("#0CFFFFFF"),
            glassStroke = Color.parseColor("#4D34D399"),
            sheetStart = Color.parseColor("#F207241C"),
            sheetEnd = Color.parseColor("#F703120E")
        ),
        GlassTheme(
            id = "sunset_copper",
            nameAr = "نحاس الغروب البركاني",
            nameDe = "Sunset Copper",
            bgColors = intArrayOf(Color.parseColor("#1A0B0A"), Color.parseColor("#3B1814"), Color.parseColor("#151126")),
            accentStart = Color.parseColor("#F97316"),
            accentEnd = Color.parseColor("#FCD34D"),
            glassStart = Color.parseColor("#24FFEDD5"),
            glassEnd = Color.parseColor("#0DFFFFFF"),
            glassStroke = Color.parseColor("#4DFB923C"),
            sheetStart = Color.parseColor("#F229110E"),
            sheetEnd = Color.parseColor("#F7120809")
        )
    )

    fun current(id: String): GlassTheme = themes.firstOrNull { it.id == id } ?: themes.first()

    fun backgroundDrawable(theme: GlassTheme): GradientDrawable {
        return GradientDrawable(GradientDrawable.Orientation.TL_BR, theme.bgColors)
    }

    fun glassCard(context: Context, theme: GlassTheme, radiusDp: Float = 20f): GradientDrawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(theme.glassStart, theme.glassEnd)
        ).apply {
            cornerRadius = radiusDp * d
            setStroke((1.1f * d).toInt().coerceAtLeast(1), theme.glassStroke)
        }
    }

    fun accentButton(context: Context, theme: GlassTheme, radiusDp: Float = 16f): GradientDrawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable(
            GradientDrawable.Orientation.LEFT_RIGHT,
            intArrayOf(theme.accentStart, theme.accentEnd)
        ).apply {
            cornerRadius = radiusDp * d
        }
    }

    fun bottomSheet(context: Context, theme: GlassTheme): GradientDrawable {
        val d = context.resources.displayMetrics.density
        val r = 26f * d
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(theme.sheetStart, theme.sheetEnd)
        ).apply {
            cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            setStroke((1.2f * d).toInt().coerceAtLeast(1), theme.glassStroke)
        }
    }

    fun dockOrb(context: Context, theme: GlassTheme): GradientDrawable {
        val d = context.resources.displayMetrics.density
        return GradientDrawable(
            GradientDrawable.Orientation.TL_BR,
            intArrayOf(theme.sheetStart, theme.sheetEnd)
        ).apply {
            shape = GradientDrawable.OVAL
            setStroke((1.6f * d).toInt().coerceAtLeast(2), theme.accentEnd)
        }
    }
}
