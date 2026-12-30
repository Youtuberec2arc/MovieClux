@file:OptIn(
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.material3.ExperimentalMaterial3Api::class
)

package com.hindianimestuff.app

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import kotlinx.coroutines.delay

/* ----------------------------------------------------------------------------
 * OTT-style building blocks (streaming-app look): logo bar, category pills, hero carousel with dots,
 * list cards (favourites), cast avatars. Used by the Home tab, Favourites and the HD detail screen.
 * -------------------------------------------------------------------------- */

/** One slide of the hero carousel (an anime item or an HD title). */
class HeroCard(val key: String, val title: String, val subtitle: String, val poster: String, val badge: String, val onClick: () -> Unit)

/** Logo + wordmark on the left, search on the right. */
@Composable
fun OttTopBar(onSearch: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.logo), null, Modifier.size(34.dp).clip(RoundedCornerShape(10.dp)))
        Spacer(Modifier.width(10.dp))
        Text("HINDI", color = C.Accent, fontFamily = AppFonts.display, fontWeight = FontWeight.Black, fontSize = 21.sp, letterSpacing = 0.5.sp)
        Text("ANIMESTUFF", color = C.Text, fontFamily = AppFonts.display, fontWeight = FontWeight.Black, fontSize = 21.sp, letterSpacing = 0.5.sp, modifier = Modifier.weight(1f))
        TopIcon(R.drawable.ic_search, C.Text, onSearch)
    }
}

/** Rounded category pills (Anime · Movies · Series). */
@Composable
fun OttPills(labels: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        itemsIndexed(labels) { i, label ->
            val on = i == selected
            val shape = RoundedCornerShape(999.dp)
            Text(
                label, color = if (on) Color.White else C.TextSecondary, fontSize = 13.sp, fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier.clip(shape).background(if (on) C.Accent else Color(0xFF1B1B1B))
                    .border(1.dp, if (on) C.Accent else Color(0xFF303030), shape)
                    .clickable { onSelect(i) }.padding(horizontal = 17.dp, vertical = 9.dp)
            )
        }
    }
}

/** Big rounded poster card with rating badge, title + genres, and pager dots underneath. */
@Composable
fun OttHero(cards: List<HeroCard>) {
    if (cards.isEmpty()) return
    val pager = rememberPagerState(pageCount = { cards.size })
    LaunchedEffect(cards.size) {
        while (cards.size > 1) {
            delay(4500)
            pager.animateScrollToPage((pager.currentPage + 1) % cards.size)
        }
    }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        HorizontalPager(state = pager, contentPadding = PaddingValues(horizontal = 16.dp), pageSpacing = 12.dp, modifier = Modifier.fillMaxWidth()) { page ->
            val c = cards[page]
            Box(Modifier.fillMaxWidth().aspectRatio(0.88f).clip(RoundedCornerShape(14.dp)).background(C.Surface3).clickable { c.onClick() }) {
                AsyncImage(
                    model = c.poster, contentDescription = c.title, contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(colorStops = arrayOf(0f to Color(0x08000000), 0.30f to Color(0x12000000), 0.56f to Color(0x66000000), 0.78f to Color(0xD9000000), 1f to Color(0xF5050505)))))
                if (c.badge.isNotBlank()) {
                    Text(
                        c.badge, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.TopEnd).padding(14.dp).clip(RoundedCornerShape(8.dp)).background(C.Gold)
                            .padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
                Column(Modifier.align(Alignment.BottomStart).padding(start = 18.dp, end = 18.dp, bottom = 16.dp)) {
                    Text(
                        c.title, color = Color.White, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, lineHeight = 29.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis
                    )
                    if (c.subtitle.isNotBlank()) {
                        Spacer(Modifier.height(3.dp))
                        Text(c.subtitle, color = Color(0xCCFFFFFF), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        if (cards.size > 1) {
            Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                for (i in cards.indices) {
                    val on = pager.currentPage == i
                    Box(
                        Modifier.padding(horizontal = 3.dp).height(5.dp).width(if (on) 18.dp else 5.dp)
                            .clip(RoundedCornerShape(99.dp)).background(if (on) C.Accent else C.Surface3)
                    )
                }
            }
        }
    }
}

/** Favourites-style list card: poster thumb, title, genre + rating chips, small meta line, heart. */
@Composable
fun OttListCard(poster: String, title: String, tag: String, rating: String, meta: String, onClick: () -> Unit, onHeart: () -> Unit) {
    val shape = RoundedCornerShape(20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(C.Surface).border(1.dp, C.Border, shape).clickable(onClick = onClick).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = poster, contentDescription = title, contentScale = ContentScale.Crop,
            modifier = Modifier.width(74.dp).height(98.dp).clip(RoundedCornerShape(14.dp)).background(C.Surface3)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = C.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 19.sp)
            Spacer(Modifier.height(7.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (tag.isNotBlank()) {
                    Text(tag, color = C.TextSecondary, fontSize = 11.sp, maxLines = 1, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.Surface3).padding(horizontal = 9.dp, vertical = 4.dp))
                }
                if (rating.isNotBlank()) {
                    Text("★ $rating", color = C.Gold, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clip(RoundedCornerShape(8.dp)).background(C.Surface3).padding(horizontal = 9.dp, vertical = 4.dp))
                }
            }
            if (meta.isNotBlank()) {
                Spacer(Modifier.height(7.dp))
                Text(meta, color = C.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(999.dp)).clickable(onClick = onHeart), contentAlignment = Alignment.Center) {
            Ic(R.drawable.ic_favorite, C.Accent, 22.dp)
        }
    }
}

/** Cast: round avatars (initial letter on a gradient) with the name underneath. */
@Composable
fun CastRow(names: List<String>) {
    if (names.isEmpty()) return
    val tints = listOf(Color(0xFF2D9CFF), Color(0xFF7C5CFF), Color(0xFF14B8A6), Color(0xFFEC4899), Color(0xFFF59E0B), Color(0xFF22C55E))
    LazyRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        itemsIndexed(names) { i, n ->
            Column(Modifier.width(72.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                val t = tints[(n.hashCode() and 0x7fffffff) % tints.size]
                Box(
                    Modifier.size(62.dp).clip(RoundedCornerShape(999.dp)).background(Brush.linearGradient(listOf(t, t.copy(alpha = 0.55f)))),
                    contentAlignment = Alignment.Center
                ) { Text((n.trim().firstOrNull() ?: '?').uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp) }
                Spacer(Modifier.height(6.dp))
                Text(n, color = C.TextSecondary, fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 14.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            }
        }
    }
}
