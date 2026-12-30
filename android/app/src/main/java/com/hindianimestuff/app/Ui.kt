@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.hindianimestuff.app

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* ----------------------------------------------------------------------------
 * Small reusable UI kit: glass ("glassmorphism") surfaces, section headers, chips,
 * the floating bottom bar. Pure Compose (no extra libraries), SVG vector icons only.
 * -------------------------------------------------------------------------- */

/** Translucent card: soft gradient sheen + hairline gradient border. Works in light and dark theme. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(18.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val dark = Store.dark.value
    val sheen = if (dark) Brush.verticalGradient(listOf(Color(0x2EFFFFFF), Color(0x0AFFFFFF)))
    else Brush.verticalGradient(listOf(Color(0xF2FFFFFF), Color(0xCCFFFFFF)))
    val rim = if (dark) Brush.linearGradient(listOf(Color(0x44FFFFFF), Color(0x0FFFFFFF)))
    else Brush.linearGradient(listOf(Color(0x24000000), Color(0x0A000000)))
    var m = modifier.clip(shape).background(C.Surface.copy(alpha = if (dark) 0.78f else 0.9f)).background(sheen).border(1.dp, rim, shape)
    if (onClick != null) m = m.clickable(onClick = onClick)
    Box(m, content = content)
}

/** Icon + text on one line (used instead of emojis). */
@Composable
fun IconLabel(icon: Int, text: String, tint: Color = C.Accent, color: Color = C.Text, size: Int = 15) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Ic(icon, tint, (size + 5).dp)
        Spacer(Modifier.width(8.dp))
        Text(text, color = color, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = size.sp)
    }
}

/** Pulsing-looking "live" dot used for ONGOING. */
@Composable
fun LiveDot(size: Int = 7) {
    Box(Modifier.size(size.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xFFE11D48)))
}

/** OTT row header:  "Hollywood                        See all" (title left, blue action right). */
@Composable
fun SectionHeader(title: String, live: Boolean = false, action: String? = null, onAction: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (live) { LiveDot(); Spacer(Modifier.width(7.dp)) }
        Text(title, color = C.Text, fontSize = 17.sp, fontFamily = AppFonts.display, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        if (action != null && onAction != null) {
            Text(
                if (action.equals("View all", true)) "See all" else action, color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable(onClick = onAction).padding(horizontal = 8.dp, vertical = 6.dp)
            )
        }
    }
}

/** Rounded glass chip with an optional leading SVG icon. */
@Composable
fun GlassChip(text: String, selected: Boolean = false, icon: Int? = null, onClick: () -> Unit) {
    val shape = RoundedCornerShape(99.dp)
    val base = Modifier.clip(shape)
    val m = if (selected) base.background(Brush.horizontalGradient(listOf(C.Accent, C.Accent2)))
    else base.background(C.Surface.copy(alpha = 0.8f)).border(1.dp, C.Border, shape)
    Row(m.clickable(onClick = onClick).padding(horizontal = 13.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { Ic(icon, if (selected) Color.White else C.Muted, 15.dp); Spacer(Modifier.width(6.dp)) }
        Text(text, color = if (selected) Color.White else C.TextSecondary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

/** OTT floating bottom bar: dark rounded pill, icons only, the active icon glows blue. items = (id, icon, label). */
@Composable
fun GlassNavBar(items: List<Triple<Int, Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    val dark = Store.dark.value
    val pill = if (dark) Color(0xFF17181C) else Color(0xFFFFFFFF)
    val shape = RoundedCornerShape(32.dp)
    Box(Modifier.fillMaxWidth().background(C.Bg).padding(horizontal = 22.dp).padding(top = 6.dp, bottom = 10.dp).navigationBarsPadding()) {
        Row(
            Modifier.fillMaxWidth().height(62.dp).clip(shape).background(pill).border(1.dp, C.Border, shape),
            horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEach { (id, icon, _) ->
                val sel = selected == id
                Box(
                    Modifier.weight(1f).fillMaxHeight().clickable(
                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { onSelect(id) },
                    contentAlignment = Alignment.Center
                ) {
                    if (sel) {
                        Box(
                            Modifier.size(48.dp).clip(RoundedCornerShape(999.dp))
                                .background(Brush.radialGradient(listOf(C.Accent.copy(alpha = 0.34f), Color.Transparent)))
                        )
                    }
                    Ic(icon, if (sel) C.Accent else C.Muted, if (sel) 26.dp else 24.dp)
                }
            }
        }
    }
}

/** Flat bottom bar - same look as the website's: thin top line, no pill / glass background, small
 *  UPPERCASE labels, line icons; the active tab turns accent coloured. items = (id, icon, label). */
@Composable
fun SiteNavBar(items: List<Triple<Int, Int, String>>, selected: Int, onSelect: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().background(C.Bg).navigationBarsPadding()) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(C.Border))
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            items.forEach { (id, icon, label) ->
                val sel = selected == id
                val tint = if (sel) C.Accent else C.Muted
                Column(
                    Modifier.weight(1f).clickable(
                        interactionSource = androidx.compose.runtime.remember { androidx.compose.foundation.interaction.MutableInteractionSource() },
                        indication = null
                    ) { onSelect(id) }.padding(top = 8.dp, bottom = 7.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Ic(icon, tint, 24.dp)
                    Spacer(Modifier.height(3.dp))
                    Text(
                        label.uppercase(), fontSize = 9.5.sp, color = tint, maxLines = 1, letterSpacing = 0.6.sp,
                        fontWeight = if (sel) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
