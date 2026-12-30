@file:OptIn(androidx.compose.ui.text.ExperimentalTextApi::class)

package com.hindianimestuff.app

import android.content.Context
import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

/**
 * The website's fonts: DM Sans (body) + Space Grotesk (headings).
 * The two .ttf files are downloaded into  assets/fonts/  by the GitHub Action (or run get_fonts.sh once and
 * commit them). If a file is missing or broken the app silently keeps the system font - it never crashes.
 */
object AppFonts {
    var body: FontFamily = FontFamily.Default
    var display: FontFamily = FontFamily.Default

    private fun isTtf(ctx: Context, name: String): Boolean = runCatching {
        ctx.assets.open("fonts/$name").use { s ->
            val h = ByteArray(4); s.read(h)
            (h[0].toInt() == 0 && h[1].toInt() == 1 && h[2].toInt() == 0 && h[3].toInt() == 0) ||   // TrueType
                String(h) == "OTTO" || String(h) == "true"
        }
    }.getOrDefault(false)

    private fun family(ctx: Context, file: String, weights: List<Int>): FontFamily? = runCatching {
        FontFamily(weights.map { w ->
            Font("fonts/$file", ctx.assets, FontWeight(w), FontStyle.Normal, FontVariation.Settings(FontVariation.weight(w)))
        })
    }.getOrNull()

    fun init(ctx: Context) {
        if (isTtf(ctx, "DMSans.ttf")) family(ctx, "DMSans.ttf", listOf(400, 500, 600, 700))?.let { body = it }
        if (isTtf(ctx, "SpaceGrotesk.ttf")) family(ctx, "SpaceGrotesk.ttf", listOf(500, 700))?.let { display = it }
    }

    /** Material typography using the site's fonts. */
    fun typography(): Typography {
        val t = Typography()
        return t.copy(
            displayLarge = t.displayLarge.copy(fontFamily = display), displayMedium = t.displayMedium.copy(fontFamily = display),
            displaySmall = t.displaySmall.copy(fontFamily = display), headlineLarge = t.headlineLarge.copy(fontFamily = display),
            headlineMedium = t.headlineMedium.copy(fontFamily = display), headlineSmall = t.headlineSmall.copy(fontFamily = display),
            titleLarge = t.titleLarge.copy(fontFamily = display), titleMedium = t.titleMedium.copy(fontFamily = display),
            titleSmall = t.titleSmall.copy(fontFamily = display),
            bodyLarge = t.bodyLarge.copy(fontFamily = body), bodyMedium = t.bodyMedium.copy(fontFamily = body),
            bodySmall = t.bodySmall.copy(fontFamily = body), labelLarge = t.labelLarge.copy(fontFamily = body),
            labelMedium = t.labelMedium.copy(fontFamily = body), labelSmall = t.labelSmall.copy(fontFamily = body)
        )
    }
}
