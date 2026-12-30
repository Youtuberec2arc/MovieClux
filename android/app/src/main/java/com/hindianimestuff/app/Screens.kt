@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
)

package com.hindianimestuff.app

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.Image
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.text.KeyboardOptions

private const val TAB_HOME = 0
private const val TAB_TRENDING = 1
private const val TAB_SEARCH = 2
private const val TAB_RECENT = 3
private const val TAB_MORE = 4

@Composable
fun MainScreen(
    vm: AppViewModel, onOpen: (String) -> Unit,
    onOpenPage: (String, String) -> Unit, onViewAll: (String) -> Unit, onWatch: (String) -> Unit,
    onNav: (String) -> Unit
) {
    var tab by rememberSaveable { mutableStateOf(TAB_HOME) }
    val items by vm.items.collectAsState()
    val loading by vm.loading.collectAsState()
    val hist by Store.history
    var showLogin by remember { mutableStateOf(false) }
    if (showLogin) LoginDialog { showLogin = false }

    CompositionLocalProvider(LocalOpenLogin provides { showLogin = true }) {

    Scaffold(
        containerColor = C.Bg,
        bottomBar = {
            GlassNavBar(
                items = listOf(
                    Triple(TAB_HOME, R.drawable.ic_home_o, "Home"),
                    Triple(TAB_TRENDING, R.drawable.ic_flame_o, "Trending"),
                    Triple(TAB_SEARCH, R.drawable.ic_search_o, "Search"),
                    Triple(TAB_RECENT, R.drawable.ic_history, "Recent"),
                    Triple(TAB_MORE, R.drawable.ic_menu_o, "Menu")
                ),
                selected = tab, onSelect = { tab = it }
            )
        }
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(C.Bg)) {
            if (loading && items.isEmpty()) {
                CircularProgressIndicator(Modifier.align(Alignment.Center), color = C.Accent)
            } else when (tab) {
                TAB_HOME -> HomeTab(items, onOpen, onWatch, onViewAll, onNav, hist, { tab = TAB_RECENT }) { tab = TAB_SEARCH }
                TAB_TRENDING -> TrendingTab(items, onOpen)
                TAB_SEARCH -> SearchTab(items, onOpen)
                TAB_RECENT -> RecentTab(items, hist, onNav)
                else -> MoreTab(vm, onNav) { tab = TAB_RECENT }
            }
        }
    }
    }
}

@Composable
fun TopIcon(res: Int, tint: Color = C.Text, onClick: () -> Unit) {
    Box(Modifier.size(40.dp).clip(RoundedCornerShape(999.dp)).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Ic(res, tint, 22.dp)
    }
}

/** Person icon, or the user's initial once logged in. */
@Composable
fun AccountButton(tint: Color = C.Text) {
    val open = LocalOpenLogin.current
    val u by Store.user
    val usr = u
    if (usr == null) TopIcon(R.drawable.ic_person, tint) { open() }
    else Box(Modifier.size(40.dp).clickable { open() }, contentAlignment = Alignment.Center) {
        Box(Modifier.size(28.dp).clip(RoundedCornerShape(999.dp)).background(C.Accent), contentAlignment = Alignment.Center) {
            Text((usr.name.ifBlank { usr.email }.firstOrNull() ?: '?').uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
        }
    }
}

@Composable
private fun TopBar(title: String? = null, onSearch: (() -> Unit)? = null, showTheme: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(painterResource(R.drawable.logo), null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
        Spacer(Modifier.width(10.dp))
        Text(title ?: "HindiAnimestuff", color = C.Text, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, modifier = Modifier.weight(1f))
        if (showTheme) TopIcon(R.drawable.ic_theme) { Store.toggleDark() }
        if (onSearch != null) TopIcon(R.drawable.ic_search, onClick = onSearch)
        AccountButton()
    }
}

private val GRID_PAD = PaddingValues(start = 14.dp, end = 14.dp, bottom = 16.dp)

@Composable
private fun HomeTab(
    items: List<Item>, onOpen: (String) -> Unit, onWatch: (String) -> Unit,
    onViewAll: (String) -> Unit, onNav: (String) -> Unit, hist: List<Hist>, onRecent: () -> Unit, onSearch: () -> Unit
) {
    val ctx = LocalContext.current
    var cat by rememberSaveable { mutableStateOf(0) }   // 0 Anime · 1 Movies · 2 Series
    val side = Modifier.padding(horizontal = 16.dp)

    val anime = remember(items) { items.filter { it.category == "anime" } }
    val animeHero = remember(anime) {
        val flagged = anime.filter { it.trending }
        val base = if (flagged.isNotEmpty()) flagged else anime.sortedByDescending { it.ratingValue }
        base.distinctBy { it.title }.take(6)
    }
    val ongoing = remember(anime) { anime.filter { it.ongoing }.take(12) }
    val latestAnime = remember(anime) { anime.take(12) }
    val animeMovies = remember(anime) { anime.filter { it.type == "Movie" }.sortedByDescending { it.ratingValue }.take(12) }
    val filmyMovies = remember(items) { items.filter { it.category == "movies" } }
    val filmySeries = remember(items) { items.filter { it.category == "series" } }

    fun heroOfItems(list: List<Item>): List<HeroCard> =
        list.sortedByDescending { it.ratingValue }.distinctBy { it.title }.take(6).map { h ->
            HeroCard(h.id, h.title, h.genres.take(3).joinToString(", "), posterUrl(h.poster, 780), if (h.ratingValue > 0) "★ ${h.rating}" else "") { onOpen(h.id) }
        }

    LazyColumn(contentPadding = PaddingValues(bottom = 20.dp), modifier = Modifier.fillMaxSize()) {
        item { OttTopBar(onSearch) }
        item { OttPills(listOf("Anime", "Movies", "Series"), cat) { cat = it } }

        when (cat) {
            0 -> {
                if (animeHero.isNotEmpty()) item {
                    OttHero(animeHero.map { h ->
                        HeroCard(h.id, h.title, h.genres.take(3).joinToString(", "), posterUrl(h.poster, 780), if (h.ratingValue > 0) "★ ${h.rating}" else "") { onOpen(h.id) }
                    })
                }
                if (hist.isNotEmpty()) item { Box(side) { ContinueRow(hist, items, onNav, onRecent) } }
                if (ongoing.isNotEmpty()) item { Box(side) { HomeSection("Ongoing", ongoing, onOpen, live = true) { onViewAll("ongoing") } } }
                if (latestAnime.isNotEmpty()) item { Box(side) { HomeSection("Latest Anime", latestAnime, onOpen) { onViewAll("anime") } } }
                if (animeMovies.isNotEmpty()) item { Box(side) { HomeSection("Anime Movies", animeMovies, onOpen) { onViewAll("animemovies") } } }
            }
            1, 2 -> {
                val isMovies = cat == 1
                val list = if (isMovies) filmyMovies else filmySeries
                if (list.isEmpty()) item { Text("No titles here yet.", color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(24.dp)) }
                else {
                    item { OttHero(heroOfItems(list)) }
                    item { Box(side) { HomeSection("Latest", list.take(12), onOpen) { onViewAll(if (isMovies) "movies" else "series") } } }
                    val top = list.sortedByDescending { it.ratingValue }.take(12)
                    item { Box(side) { HomeSection("Top Rated", top, onOpen) { onViewAll(if (isMovies) "movies" else "series") } } }
                }
            }
        }
        item { Box(side) { TelegramCard { openUrl(ctx, Config.TELEGRAM) } } }
    }
}

/** What a Recently-watched entry is, resolved against the anime catalog / the HD catalog. */
private class RecentView(val h: Hist, val title: String, val poster: String, val chip: String, val route: String)

private fun recentViews(hist: List<Hist>, items: List<Item>): List<RecentView> = hist.mapNotNull { h ->
    if (h.k == "h") return@mapNotNull null
    val x = items.lastOrNull { it.id == h.id } ?: return@mapNotNull null
    val chip = if (h.ep.isNotBlank() && h.ep != "main") "EP ${h.ep}" else "Resume"
    RecentView(h, x.title, x.poster, chip, "player/" + android.net.Uri.encode(h.id) + "?ep=" + android.net.Uri.encode(h.ep))
}

/** "Continue watching" - wide cards: resume where you left off (anime episode, HD movie / series). */
@Composable
private fun ContinueRow(hist: List<Hist>, items: List<Item>, onNav: (String) -> Unit, onAll: () -> Unit) {
    val list = remember(hist, items) { recentViews(hist, items).take(10) }
    if (list.isEmpty()) return
    Column {
        SectionHeader("Continue Watching", action = "View all", onAction = onAll)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.h.k + ":" + it.h.id }) { v ->
                Box(
                    Modifier.width(236.dp).height(132.dp).clip(RoundedCornerShape(18.dp)).background(C.Surface3).clickable { onNav(v.route) }
                ) {
                    AsyncImage(model = v.poster, contentDescription = v.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x14000000), Color(0xE6000000)))))
                    Column(Modifier.align(Alignment.BottomStart).padding(12.dp).fillMaxWidth(0.82f)) {
                        Text(
                            v.chip, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(C.Accent).padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                        Spacer(Modifier.height(5.dp))
                        Text(v.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 17.sp)
                    }
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(12.dp).size(36.dp).clip(RoundedCornerShape(999.dp)).background(Color(0xCCFFFFFF)),
                        contentAlignment = Alignment.Center
                    ) { Ic(R.drawable.ic_play, Color(0xFF111111), 20.dp) }
                }
            }
        }
    }
}

@Composable
private fun HomeSection(title: String, list: List<Item>, onOpen: (String) -> Unit, live: Boolean = false, onViewAll: () -> Unit) {
    Column {
        SectionHeader(title, live = live, action = "View all", onAction = onViewAll)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(list, key = { it.id }) { it2 -> PosterCard(it2, { onOpen(it2.id) }, Modifier.width(118.dp)) }
        }
    }
}

/** Big edge-to-edge OTT hero: poster fills the width, fades into the page background,
 *  logo + search float on top, title / meta / buttons sit at the bottom, auto-slides every 5s. */
@Composable
private fun HeroBanner(list: List<Item>, onOpen: (String) -> Unit, onWatch: (String) -> Unit, onSearch: () -> Unit) {
    val pager = rememberPagerState(pageCount = { list.size })
    LaunchedEffect(list.size) {
        while (list.size > 1) {
            delay(5000)
            pager.animateScrollToPage((pager.currentPage + 1) % list.size)
        }
    }
    Box(Modifier.fillMaxWidth().aspectRatio(0.78f)) {
        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            val h = list[page]
            Box(Modifier.fillMaxSize().background(C.Surface3).clickable { onOpen(h.id) }) {
                AsyncImage(
                    model = posterUrl(h.poster, 780), contentDescription = h.title,
                    contentScale = ContentScale.Crop, alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
                // dark top (for the logo/search), clear middle (poster shows), fade into the page at the bottom
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color(0xB3000000),
                                0.22f to Color(0x00000000),
                                0.50f to Color(0x00000000),
                                0.80f to Color(0xE6000000),
                                1f to C.Bg
                            )
                        )
                    )
                )
                Column(
                    Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = 34.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        h.title, color = Color.White, fontFamily = AppFonts.display, fontWeight = FontWeight.Black, fontSize = 30.sp, lineHeight = 34.sp,
                        maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                    Spacer(Modifier.height(8.dp))
                    // ★ 9.4  •  2025  •  Action · Fantasy · Drama
                    val meta = buildList {
                        if (h.year.isNotBlank()) add(h.year)
                        if (h.genres.isNotEmpty()) add(h.genres.take(3).joinToString(" · "))
                    }.joinToString("  •  ")
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(meta, color = Color(0xE6FFFFFF), fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (h.description.isNotBlank()) {
                        Spacer(Modifier.height(8.dp))
                        Text(
                            h.description, color = Color(0xCCFFFFFF), fontSize = 12.sp, lineHeight = 17.sp,
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp)).background(Color.White)
                                .clickable { if (h.playableEps.isNotEmpty()) onWatch(h.id) else onOpen(h.id) }
                                .padding(horizontal = 26.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Ic(R.drawable.ic_play, Color.Black, 20.dp)
                            Spacer(Modifier.width(6.dp))
                            Text("Watch Now", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                        }
                        Row(
                            Modifier.clip(RoundedCornerShape(10.dp)).background(Color(0x55FFFFFF))
                                .clickable { onOpen(h.id) }
                                .padding(horizontal = 22.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Details", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        }
                    }
                }
            }
        }
        // floating top bar over the poster
        Row(
            Modifier.fillMaxWidth().align(Alignment.TopStart).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Image(painterResource(R.drawable.logo), null, Modifier.size(32.dp).clip(RoundedCornerShape(8.dp)))
            Spacer(Modifier.width(10.dp))
            Text("HindiAnimestuff", color = Color.White, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, modifier = Modifier.weight(1f))
            TopIcon(R.drawable.ic_theme, Color.White) { Store.toggleDark() }
            TopIcon(R.drawable.ic_search, Color.White, onSearch)
            AccountButton(Color.White)
        }
        // slide indicators
        if (list.size > 1) {
            Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 12.dp), horizontalArrangement = Arrangement.Center) {
                list.indices.forEach { i ->
                    Box(
                        Modifier.padding(horizontal = 3.dp).height(4.dp)
                            .width(if (i == pager.currentPage) 22.dp else 8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(if (i == pager.currentPage) C.Accent else Color(0x66FFFFFF))
                    )
                }
            }
        }
    }
}

/* --------------------------- VIEW ALL (category) --------------------------- */
// Native list for every menu category: anime, animemovies, movies, series, ongoing, trending, az, all (genres)
@Composable
fun CategoryScreen(vm: AppViewModel, cat: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val items by vm.items.collectAsState()
    var chip by rememberSaveable { mutableStateOf("All") }
    val title = when (cat) {
        "anime" -> "Anime"; "animemovies" -> "Anime Movies"; "movies" -> "Movies"; "series" -> "Series"
        "ongoing" -> "Ongoing"; "trending" -> "Trending"; "az" -> "A – Z"; else -> "Genres"
    }
    val inCat = remember(items, cat) {
        when (cat) {
            "animemovies" -> items.filter { it.category == "anime" && it.type == "Movie" }.sortedByDescending { it.ratingValue }
            "ongoing" -> items.filter { it.category == "anime" && it.ongoing }
            "trending" -> {
                val flagged = items.filter { it.trending }
                (if (flagged.size >= 10) flagged else items.sortedByDescending { it.ratingValue }).take(80)
            }
            "az" -> items.sortedBy { it.title.lowercase() }
            "all" -> items
            else -> items.filter { it.category == cat }
        }
    }
    val isAz = cat == "az"
    val chips = remember(inCat, isAz) {
        if (isAz) listOf("All") + ('A'..'Z').map { it.toString() } + "#"
        else listOf("All") + inCat.flatMap { it.genres }.groupingBy { it }.eachCount()
            .entries.sortedByDescending { it.value }.take(if (cat == "all") 40 else 18).map { it.key }
    }
    fun letter(t: String): String { val c = t.trim().firstOrNull()?.uppercaseChar() ?: '#'; return if (c in 'A'..'Z') c.toString() else "#" }
    val list = remember(inCat, chip, isAz) {
        when {
            chip == "All" -> inCat
            isAz -> inCat.filter { letter(it.title) == chip }
            else -> inCat.filter { chip in it.genres }
        }
    }

    Column(Modifier.fillMaxSize().background(C.Bg)) {
        TopRow(title, onBack) { AccountButton() }
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            contentPadding = GRID_PAD,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(chips) { g -> Chip(g, chip == g) { chip = g } }
                    }
                    Text("${list.size} titles", color = C.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
            items(list, key = { it.id }) { it2 -> PosterCard(it2, { onOpen(it2.id) }) }
        }
    }
}

/* --------------------------- FAVOURITES (from Menu) --------------------------- */
@Composable
fun FavouritesScreen(vm: AppViewModel, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val items by vm.items.collectAsState()
    val favs by vm.favs.collectAsState()
    val animeFavs = items.filter { it.id in favs }
    Column(Modifier.fillMaxSize().background(C.Bg)) {
        TopRow("My Favourites", onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxSize()
        ) {
            if (animeFavs.isEmpty()) item {
                Text("Nothing here yet. Tap the heart on any title to save it.", color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp))
            }
            items(animeFavs, key = { "a:" + it.id }) { it2 ->
                OttListCard(
                    poster = posterUrl(it2.poster, 342), title = it2.displayTitle,
                    tag = it2.genres.firstOrNull().orEmpty(), rating = it2.rating.takeIf { r -> r.isNotBlank() && r != "0" }.orEmpty(),
                    meta = listOf(it2.type, it2.year).filter { m -> m.isNotBlank() }.joinToString(" · "),
                    onClick = { onOpen(it2.id) }, onHeart = { vm.toggleFav(it2.id) }
                )
            }
        }
    }
}

/* ----------------------------- TRENDING ----------------------------- */
@Composable
private fun TrendingTab(items: List<Item>, onOpen: (String) -> Unit) {
    val list = remember(items) {
        val flagged = items.filter { it.trending }
        (if (flagged.size >= 10) flagged else items.sortedByDescending { it.ratingValue }).take(60)
    }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column { TopBar("Trending"); Spacer(Modifier.height(4.dp)) }
        }
        items(list, key = { it.id }) { it2 -> PosterCard(it2, { onOpen(it2.id) }) }
    }
}

/* ------------------------------ SEARCH ------------------------------ */
@Composable
private fun SearchTab(items: List<Item>, onOpen: (String) -> Unit) {
    var q by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("All") }
    var genre by rememberSaveable { mutableStateOf("") }
    val recent by Store.recent
    val filters = listOf("All", "Anime", "Movies", "Series", "Ongoing")
    val genres = remember(items) { items.flatMap { it.genres }.groupingBy { it }.eachCount().entries.sortedByDescending { it.value }.take(24).map { it.key } }
    val trending = remember(items) { items.filter { it.trending }.map { it.title }.distinct().take(8) }
    val term = q.trim().lowercase()
    val active = term.length >= 2 || genre.isNotEmpty() || filter != "All"

    val results = remember(items, term, filter, genre) {
        if (!active) emptyList()
        else items.filter { it ->
            val okFilter = when (filter) {
                "Anime" -> it.category == "anime"; "Movies" -> it.category == "movies"
                "Series" -> it.category == "series"; "Ongoing" -> it.ongoing; else -> true
            }
            val okGenre = genre.isEmpty() || genre in it.genres
            val okText = term.length < 2 || it.title.lowercase().contains(term) ||
                it.genres.any { g -> g.lowercase().contains(term) } || it.languages.any { l -> l.lowercase().contains(term) }
            okFilter && okGenre && okText
        }.sortedWith(
            compareByDescending<Item> { if (term.length >= 2 && it.title.lowercase().startsWith(term)) 1 else 0 }
                .thenByDescending { it.ratingValue }
        ).take(150)
    }
    fun open(id: String) { Store.addRecent(q); onOpen(id) }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                TopBar("Search")
                OutlinedTextField(
                    value = q, onValueChange = { q = it }, singleLine = true,
                    placeholder = { Text("Search anime, movies, series…") },
                    leadingIcon = { Ic(R.drawable.ic_search, C.Accent, 20.dp) },
                    trailingIcon = {
                        if (q.isNotEmpty()) Box(Modifier.size(36.dp).clip(RoundedCornerShape(999.dp)).clickable { q = "" }, contentAlignment = Alignment.Center) {
                            Ic(R.drawable.ic_close, C.Muted, 18.dp)
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { Store.addRecent(q) }),
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = C.Text, unfocusedTextColor = C.Text,
                        focusedBorderColor = C.Accent, unfocusedBorderColor = C.Border,
                        cursorColor = C.Accent, focusedContainerColor = C.Surface, unfocusedContainerColor = C.Surface,
                        focusedPlaceholderColor = C.Muted, unfocusedPlaceholderColor = C.Muted
                    )
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(filters) { f -> Chip(f, filter == f) { filter = f } } }
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(genres) { g -> Chip(g, genre == g) { genre = if (genre == g) "" else g } }
                }
                Spacer(Modifier.height(10.dp))
                if (!active) {
                    if (recent.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Recent searches", color = C.Text, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            Text("Clear", color = C.Accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.clip(RoundedCornerShape(8.dp)).clickable { Store.clearRecent() }.padding(8.dp))
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(recent) { r -> GlassChip(r, false, R.drawable.ic_history) { q = r } } }
                        Spacer(Modifier.height(14.dp))
                    }
                    if (trending.isNotEmpty()) {
                        Box(Modifier.padding(bottom = 8.dp)) { IconLabel(R.drawable.ic_flame, "Trending now") }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items(trending) { t -> GlassChip(t, false, R.drawable.ic_trending) { q = t } } }
                    }
                    Text("Search by title, genre or language — or pick a filter above.", color = C.Muted, fontSize = 12.sp, modifier = Modifier.padding(top = 14.dp))
                } else {
                    Text(
                        if (results.isEmpty()) "No results" + if (term.isNotEmpty()) " for “${q.trim()}”" else "" else "${results.size} results",
                        color = C.Muted, fontSize = 13.sp, modifier = Modifier.padding(bottom = 2.dp)
                    )
                }
            }
        }
        items(results, key = { it.id }) { it2 -> PosterCard(it2, { open(it2.id) }) }
    }
}

/* --------------------------- RECENTLY WATCHED --------------------------- */
@Composable
private fun RecentTab(items: List<Item>, hist: List<Hist>, onNav: (String) -> Unit) {
    val ctx = LocalContext.current
    val user by Store.user
    val openLogin = LocalOpenLogin.current
    val list = remember(hist, items) { recentViews(hist, items) }
    LazyVerticalGrid(
        columns = GridCells.Fixed(3), contentPadding = GRID_PAD,
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column {
                TopBar("Recently Watched")
                if (user == null) {
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(C.AccentSoft).clickable { openLogin() }.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Ic(R.drawable.ic_person, C.Accent, 22.dp)
                        Spacer(Modifier.width(10.dp))
                        Text("Log in to keep Recently Watched synced on all your devices.", color = C.Text, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text("Login ›", color = C.Accent, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
                    }
                }
                if (list.isEmpty()) {
                    Text(
                        "Nothing here yet. Start watching any anime, movie or series and it shows up here automatically.",
                        color = C.Muted, fontSize = 14.sp, modifier = Modifier.padding(top = 24.dp)
                    )
                } else {
                    Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.End) {
                        Text(
                            "Clear all", color = C.Accent, fontSize = 12.sp, fontWeight = FontWeight.Bold,
                            modifier = Modifier.clip(RoundedCornerShape(99.dp)).clickable { Store.clearHistory() }.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
        items(list, key = { it.h.k + ":" + it.h.id }) { v ->
            Column(Modifier.clickable { onNav(v.route) }) {
                Box {
                    AsyncImage(
                        model = v.poster, contentDescription = v.title, contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().aspectRatio(2f / 3f).clip(RoundedCornerShape(12.dp)).background(C.Surface3)
                    )
                    Text(
                        v.chip, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.align(Alignment.BottomStart).padding(6.dp).clip(RoundedCornerShape(6.dp)).background(C.Accent).padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                    Box(
                        Modifier.align(Alignment.TopEnd).padding(top = 4.dp, end = 4.dp).size(26.dp)
                            .clip(RoundedCornerShape(999.dp)).background(Color(0xB3000000)).clickable { Store.removeHistory(v.h.k, v.h.id) },
                        contentAlignment = Alignment.Center
                    ) { Ic(R.drawable.ic_close, Color.White, 14.dp) }
                }
                Spacer(Modifier.height(6.dp))
                Text(v.title, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis, lineHeight = 15.sp)
            }
        }
    }
}

/* ------------------------------- MENU ------------------------------- */
@Composable
private fun MoreTab(vm: AppViewModel, onNav: (String) -> Unit, onRecent: () -> Unit) {
    val ctx = LocalContext.current
    val openLogin = LocalOpenLogin.current
    val user by Store.user
    val dark = Store.dark.value
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        TopBar("Menu")

        // ---- profile ----
        val usr = user
        GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp), onClick = { openLogin() }) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(52.dp).clip(RoundedCornerShape(999.dp)).background(Brush.linearGradient(listOf(C.Accent, C.Accent2))),
                    contentAlignment = Alignment.Center
                ) {
                    if (usr == null) Ic(R.drawable.ic_person, Color.White, 26.dp)
                    else Text((usr.name.ifBlank { usr.email }.firstOrNull() ?: '?').uppercase(), color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        if (usr == null) "Login / Sign up" else usr.name.ifBlank { "My account" },
                        color = C.Text, fontFamily = AppFonts.display, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp
                    )
                    Text(usr?.email ?: "Keep Recently Watched on every device", color = C.Muted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Text("›", color = C.Muted, fontSize = 22.sp)
            }
        }

        // ---- shortcuts ----
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MenuTile("Recent", R.drawable.ic_history, Modifier.weight(1f)) { onRecent() }
            MenuTile("Favourites", R.drawable.ic_favorite, Modifier.weight(1f)) { onNav("favs") }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MenuTile("Trending", R.drawable.ic_flame, Modifier.weight(1f)) { onNav("list/trending") }
            MenuTile("Ongoing", R.drawable.ic_live, Modifier.weight(1f)) { onNav("list/ongoing") }
            MenuTile("A - Z", R.drawable.ic_label, Modifier.weight(1f)) { onNav("list/az") }
        }

        // ---- theme switch ----
        Spacer(Modifier.height(12.dp))
        GlassCard(Modifier.fillMaxWidth(), shape = RoundedCornerShape(18.dp), onClick = { Store.toggleDark() }) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(C.AccentSoft), contentAlignment = Alignment.Center) { Ic(R.drawable.ic_theme, C.Accent, 19.dp) }
                Spacer(Modifier.width(12.dp))
                Text(if (dark) "Dark mode" else "Light mode", color = C.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Box(Modifier.size(46.dp, 26.dp).clip(RoundedCornerShape(999.dp)).background(if (dark) C.Accent else C.Surface3)) {
                    Box(
                        Modifier.align(if (dark) Alignment.CenterEnd else Alignment.CenterStart).padding(3.dp)
                            .size(20.dp).clip(RoundedCornerShape(999.dp)).background(Color.White)
                    )
                }
            }
        }

        // ---- update app ----
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                .background(Brush.horizontalGradient(listOf(C.Accent, C.Accent2)))
                .clickable { openUrl(ctx, Config.UPDATE_URL) }.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Ic(R.drawable.ic_download, Color.White, 26.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text("Update App", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text("Download now and watch your favourite anime and movies in your language.", color = Color(0xE6FFFFFF), fontSize = 12.sp)
            }
            Text("›", color = Color.White, fontSize = 22.sp)
        }

        MenuHeading("Browse")
        MenuRow("Anime", R.drawable.ic_grid) { onNav("list/anime") }
        MenuRow("Anime Movies", R.drawable.ic_movie) { onNav("list/animemovies") }
        MenuRow("Movies", R.drawable.ic_movie) { onNav("list/movies") }
        MenuRow("Series", R.drawable.ic_tv) { onNav("list/series") }
        MenuRow("Genres", R.drawable.ic_label) { onNav("list/all") }

        MenuHeading("Help")
        MenuRow("How to Download", R.drawable.ic_help) { onNav("howto") }
        MenuRow("Report a Problem", R.drawable.ic_send) { onNav("report") }
        MenuRow("DMCA", R.drawable.ic_info) { onNav("dmca") }

        MenuHeading("Community")
        TelegramCard { openUrl(ctx, Config.TELEGRAM) }
        Spacer(Modifier.height(4.dp))

        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun MenuTile(label: String, icon: Int, modifier: Modifier, onClick: () -> Unit) {
    GlassCard(modifier, shape = RoundedCornerShape(18.dp), onClick = onClick) {
        Column(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(38.dp).clip(RoundedCornerShape(13.dp)).background(C.AccentSoft), contentAlignment = Alignment.Center) { Ic(icon, C.Accent, 22.dp) }
            Spacer(Modifier.height(7.dp))
            Text(label, color = C.Text, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

@Composable
private fun MenuHeading(text: String) {
    Text(text.uppercase(), color = C.Muted, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp,
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp, start = 4.dp))
}

@Composable
private fun MenuRow(label: String, icon: Int, accent: Boolean = false, onClick: () -> Unit) {
    GlassCard(Modifier.fillMaxWidth().padding(vertical = 4.dp), shape = RoundedCornerShape(16.dp), onClick = onClick) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(34.dp).clip(RoundedCornerShape(11.dp)).background(if (accent) Color(0x26E11D48) else C.AccentSoft),
                contentAlignment = Alignment.Center
            ) { Ic(icon, if (accent) Color(0xFFE11D48) else C.Accent, 19.dp) }
            Spacer(Modifier.width(12.dp))
            Text(label, color = C.Text, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
            Text("›", color = C.Muted, fontSize = 20.sp)
        }
    }
}
