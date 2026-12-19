package com.prismtechbd.leveluptodo.data

/** Colours as ARGB longs, so the app (Compose) and the widget (Glance) share one source. */
data class Pal(
    val ground: Long,
    val ink: Long,
    val soft: Long,
    val accent: Long,
    val onAccent: Long,
    val track: Long,
    val box: Long,
)

data class ThemeDef(
    val id: String,
    val name: String,
    val light: Pal,
    val dark: Pal,
    val glass: Boolean = false,
    /** The widget's panel colour when the theme is see-through. */
    val widgetGround: Long? = null,
)

object Themes {
    private val peachLight = Pal(0xFFFFC79B, 0xFF321800, 0xFF653E1C, 0xFF6B3900, 0xFFFFFFFF, 0xFFD4A27A, 0xFFFFB78A)
    private val peachDark = Pal(0xFF3C1E01, 0xFFFEEFE3, 0xFFCEB8A4, 0xFFFFB578, 0xFF3C1E01, 0xFF6B5037, 0xFF4A2606)
    private val graphiteLight = Pal(0xFFFFFFFF, 0xFF222222, 0xFF5C5C5C, 0xFF222222, 0xFFFFFFFF, 0xFFE2E2E2, 0xFFF0F0F0)
    private val graphiteDark = Pal(0xFF1A1A1A, 0xFFF2F2F2, 0xFFADADAD, 0xFFF2F2F2, 0xFF1A1A1A, 0xFF3A3A3A, 0xFF262626)
    private val mintLight = Pal(0xFFDFF5EA, 0xFF0E3B2A, 0xFF3D6B57, 0xFF14684A, 0xFFFFFFFF, 0xFFA9D9C2, 0xFFC7ECDB)
    private val mintDark = Pal(0xFF0F2A20, 0xFFE3F7EE, 0xFF9FC7B5, 0xFF6FD9A8, 0xFF0F2A20, 0xFF2C5242, 0xFF173A2D)
    private val lavenderLight = Pal(0xFFECE6FF, 0xFF2A1E5C, 0xFF5B4E8C, 0xFF5B3FD1, 0xFFFFFFFF, 0xFFC9BDF2, 0xFFDCD3FF)
    private val lavenderDark = Pal(0xFF1E1838, 0xFFEEE9FF, 0xFFB3A9DA, 0xFFA994FF, 0xFF1E1838, 0xFF3D3466, 0xFF2A2250)
    private val midnight = Pal(0xFF121826, 0xFFEEF2FF, 0xFFA3AECB, 0xFF8EA8FF, 0xFF121826, 0xFF2A3350, 0xFF1B2338)
    private val sunset = Pal(0xFF2B1418, 0xFFFFE9E0, 0xFFE3B3A6, 0xFFFF8A5B, 0xFF2B1418, 0xFF53302F, 0xFF3A1D22)
    private val glass = Pal(0xFF2B2350, 0xFFFFFFFF, 0xD9FFFFFF, 0xFFFFFFFF, 0xFF3A2A6B, 0x47FFFFFF, 0x26FFFFFF)

    val all = listOf(
        ThemeDef("peach", "Peach", peachLight, peachDark),
        ThemeDef("glass", "Liquid glass", glass, glass, glass = true, widgetGround = 0x99141022),
        ThemeDef("graphite", "Graphite", graphiteLight, graphiteDark),
        ThemeDef("midnight", "Midnight", midnight, midnight),
        ThemeDef("mint", "Mint", mintLight, mintDark),
        ThemeDef("lavender", "Lavender", lavenderLight, lavenderDark),
        ThemeDef("sunset", "Sunset", sunset, sunset),
    )

    fun byId(id: String?): ThemeDef = all.firstOrNull { it.id == id } ?: all.first()
}
