package com.v.island.home

import com.v.island.bubble.Glyph
import com.v.island.bubble.GlyphLayer
import com.v.island.bubble.LayerKind

object HomeGlyphs {
    private fun stroke(path: String) = Glyph(0f, 0f, 24f, 24f, listOf(GlyphLayer(path, LayerKind.Stroke, 1.8f)))

    val widgets = stroke("M6 4h2a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM16 4h2a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2zM6 14h2a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2v-2a2 2 0 0 1 2-2zM16 14h2a2 2 0 0 1 2 2v2a2 2 0 0 1-2 2h-2a2 2 0 0 1-2-2v-2a2 2 0 0 1 2-2z")
    val wallpaper = stroke("M6 4h12a3 3 0 0 1 3 3v10a3 3 0 0 1-3 3H6a3 3 0 0 1-3-3V7a3 3 0 0 1 3-3zM3.5 16.5l4.5-4.5 4 4 2.5-2.5 6 6M14.5 8.5a1.5 1.5 0 1 0 3 0a1.5 1.5 0 1 0 -3 0")
    val tune = stroke("M4 7h9M18 7h2M4 17h3M12 17h8M13 7a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0M7 17a2.5 2.5 0 1 0 5 0a2.5 2.5 0 1 0 -5 0")
    val info = stroke("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 11v5.5M12 7.5v.01")
    val remove = stroke("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M8.5 12h7")
    val add = stroke("M3 12a9 9 0 1 0 18 0a9 9 0 1 0 -18 0M12 8.5v7M8.5 12h7")
    val find = stroke("M4 11a7 7 0 1 0 14 0a7 7 0 1 0 -14 0M20 20l-4-4")
    val takeOut = stroke("M12 15V4M8 8l4-4 4 4M5 13v4a3 3 0 0 0 3 3h8a3 3 0 0 0 3-3v-4")
    val link = stroke("M10 14a4 4 0 0 0 5.66 0l3-3a4 4 0 0 0-5.66-5.66l-1 1M14 10a4 4 0 0 0-5.66 0l-3 3a4 4 0 0 0 5.66 5.66l1-1")
    val resize = stroke("M14 4h6v6M10 20H4v-6M20 4l-6.5 6.5M4 20l6.5-6.5")
}
