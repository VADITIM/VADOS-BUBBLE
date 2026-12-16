package com.v.island.vas

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.v.island.R

object Faces {
    val mono = FontFamily(Font(R.font.space_mono))
    val audiowide = FontFamily(Font(R.font.audiowide))
    val wosker = FontFamily(Font(R.font.wosker))
    val striker = FontFamily(Font(R.font.striker))
    val tanker = FontFamily(Font(R.font.tanker))
    val turnaround = FontFamily(Font(R.font.turnaround))
    val clashMedium = FontFamily(Font(R.font.clash_medium))
    val clashSemibold = FontFamily(Font(R.font.clash_semibold))
    val glowtone = FontFamily(Font(R.font.glowtone))
    val neonShine = FontFamily(Font(R.font.neon_shine))
    val neonSpark = FontFamily(Font(R.font.neon_spark))

    /* Mirrors FONT_FAMILIES in settings/Fields.kt: the index a font preference holds has to mean the same face on both sides. */
    private val stacks: List<FontFamily> = listOf(
        mono,
        FontFamily.SansSerif,
        audiowide,
        wosker,
        striker,
        FontFamily(Font(R.font.clash_extralight)),
        FontFamily(Font(R.font.clash_light)),
        FontFamily(Font(R.font.clash_regular)),
        clashMedium,
        clashSemibold,
        FontFamily(Font(R.font.clash_bold)),
        FontFamily(Font(R.font.general_extralight)),
        FontFamily(Font(R.font.general_extralight_italic)),
        FontFamily(Font(R.font.general_light)),
        FontFamily(Font(R.font.general_light_italic)),
        FontFamily(Font(R.font.general_regular)),
        FontFamily(Font(R.font.general_italic)),
        FontFamily(Font(R.font.general_medium)),
        FontFamily(Font(R.font.general_medium_italic)),
        FontFamily(Font(R.font.general_semibold)),
        FontFamily(Font(R.font.general_semibold_italic)),
        FontFamily(Font(R.font.general_bold)),
        FontFamily(Font(R.font.general_bold_italic)),
        tanker,
    )

    fun stack(index: Int): FontFamily = stacks.getOrElse(index) { mono }
}
