package com.permata.neonamp.ui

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.permata.neonamp.R
import com.permata.neonamp.data.Artists
import com.permata.neonamp.data.Genres
import com.permata.neonamp.data.Track
import java.util.Calendar

private fun greeting(): String = when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
    in 4..10 -> "Selamat pagi"
    in 11..14 -> "Selamat siang"
    in 15..17 -> "Selamat sore"
    else -> "Selamat malam"
}

/** Beranda ala Spotify: sapaan, akses cepat, baru diputar, mix per genre, artis, dan semua genre. */
@Composable
fun HomeTab(vm: PlayerViewModel) {
    val library by vm.audioLibrary.collectAsStateWithLifecycle()
    val playlists by vm.playlists.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    val alias by vm.artistAlias.collectAsStateWithLifecycle()

    val genres = remember(library) {
        library.groupBy { it.genre ?: Genres.OTHER }.toList().sortedByDescending { it.second.size }
    }
    val artists = remember(library, alias) {
        library.flatMap { t -> Artists.of(t, alias).map { it to t } }.groupBy({ it.first }, { it.second })
            .toList().sortedByDescending { it.second.size }.take(12)
    }
    val recent = history.take(12).map { it.track }
    val top = remember(history) { history.sortedByDescending { it.plays }.filter { it.plays >= 2 }.take(10).map { it.track } }

    LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), modifier = Modifier.fillMaxSize()) {
        item {
            Text(
                greeting(), color = Neon.Text, fontSize = 24.sp, fontWeight = FontWeight.Black,
                modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 10.dp),
            )
        }

        // ---------- Akses cepat (2 kolom) ----------
        item {
            val tiles = buildList {
                add(Quick("Semua lagu offline", "♥", library) { vm.openLibrary("all") })
                genres.firstOrNull { it.first == Genres.RELIGI }?.let { add(Quick("Religi", "☪", it.second) { vm.openGenre(Genres.RELIGI) }) }
                genres.firstOrNull { it.first == Genres.PODCAST }?.let { add(Quick("Podcast", "🎙", it.second) { vm.openGenre(Genres.PODCAST) }) }
                playlists.forEach { p -> add(Quick(p.name, "▣", library.filter { it.id in p.trackIds }) { vm.openLibrary("pl:${p.id}") }) }
                genres.filter { it.first != Genres.RELIGI && it.first != Genres.PODCAST }.forEach { (g, list) ->
                    add(Quick(g, Genres.icon(g), list) { vm.openGenre(g) })
                }
            }.take(8)
            if (tiles.size <= 1 && library.isEmpty()) {
                EmptyHome { vm.tab.value = 1 }
            } else {
                Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    tiles.chunked(2).forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            row.forEach { QuickTile(it, Modifier.weight(1f)) }
                            if (row.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        if (recent.isNotEmpty()) {
            item { SectionTitle("Baru diputar") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(recent, key = { "r" + it.id }) { t -> CoverCard(t.title, Artists.primary(t, alias), t.artworkUrl) { vm.playList(recent, recent.indexOf(t)) } }
                }
            }
        }

        if (genres.isNotEmpty()) {
            item { SectionTitle("Mix untuk kamu") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(genres.take(8), key = { "m" + it.first }) { (g, list) -> MixCard(g, list) { vm.playGenre(g) } }
                }
            }
        }

        if (artists.isNotEmpty()) {
            item { SectionTitle("Artis kamu") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(artists, key = { "a" + it.first }) { (name, list) ->
                        Column(
                            Modifier.width(96.dp).clickable { vm.openArtist(name) },
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Artwork(list.first().artworkUrl, 88.dp, Modifier.clip(CircleShape), corner = 44.dp)
                            Spacer(Modifier.height(6.dp))
                            Text(name, color = Neon.Text, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
                            Text("${list.size} lagu", color = Neon.Dim, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        if (top.isNotEmpty()) {
            item { SectionTitle("Paling sering kamu putar") }
            item {
                LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(top, key = { "t" + it.id }) { t -> CoverCard(t.title, Artists.primary(t, alias), t.artworkUrl) { vm.playList(top, top.indexOf(t)) } }
                }
            }
        }

        // ---------- Jelajahi semua genre ----------
        item { SectionTitle("Jelajahi genre") }
        item {
            val all = (genres.map { it.first } + listOf(Genres.RELIGI, Genres.PODCAST, Genres.POP, "Dangdut", "K-Pop", "Rock", "Indie", "EDM / DJ")).distinct()
            Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                all.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { g ->
                            val count = genres.firstOrNull { it.first == g }?.second?.size ?: 0
                            GenreCard(g, count, Modifier.weight(1f)) {
                                if (count > 0) vm.openGenre(g) else { vm.searchFilter.value = sourceFor(g); vm.onQueryChange(searchHint(g)); vm.tab.value = 1; vm.search() }
                            }
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private fun sourceFor(g: String) = when (g) {
    Genres.RELIGI -> com.permata.neonamp.data.YouTubeRepo.Filter.RELIGI
    Genres.PODCAST -> com.permata.neonamp.data.YouTubeRepo.Filter.PODCAST
    else -> com.permata.neonamp.data.YouTubeRepo.Filter.SONGS
}

private fun searchHint(g: String) = when (g) {
    Genres.RELIGI -> "sholawat terbaru"
    Genres.PODCAST -> "podcast indonesia"
    else -> "lagu $g terpopuler"
}

private class Quick(val title: String, val icon: String, val tracks: List<Track>, val onClick: () -> Unit)

@Composable
private fun QuickTile(q: Quick, modifier: Modifier) {
    Row(
        modifier
            .height(56.dp)
            .clip(HudShape(8.dp))
            .background(Neon.PanelHi)
            .clickable(onClick = q.onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).background(genreColor(q.title).copy(alpha = 0.25f)), contentAlignment = Alignment.Center) {
            val art = q.tracks.firstOrNull()?.artworkUrl
            if (art != null) Artwork(art, 56.dp, corner = 0.dp)
            else Text(q.icon, fontSize = 22.sp, color = Neon.Text)
        }
        Spacer(Modifier.width(10.dp))
        Text(q.title, color = Neon.Text, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(end = 8.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text, color = Neon.Text, fontSize = 20.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 22.dp, bottom = 10.dp),
    )
}

@Composable
private fun CoverCard(title: String, subtitle: String, art: String?, onClick: () -> Unit) {
    Column(Modifier.width(136.dp).clickable(onClick = onClick)) {
        Artwork(art, 136.dp, corner = 10.dp)
        Spacer(Modifier.height(6.dp))
        Text(title, color = Neon.Text, fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, fontWeight = FontWeight.SemiBold)
        Text(subtitle, color = Neon.Dim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun MixCard(genre: String, tracks: List<Track>, onClick: () -> Unit) {
    val c = genreColor(genre)
    Column(Modifier.width(150.dp).clickable(onClick = onClick)) {
        Box(
            Modifier.size(150.dp).clip(HudShape(12.dp))
                .background(Brush.linearGradient(listOf(c.copy(alpha = 0.95f), Neon.Violet.copy(alpha = 0.7f), Neon.Bg))),
        ) {
            // kolase 2×2 sampul lagu
            val arts = tracks.mapNotNull { it.artworkUrl }.distinct().take(4)
            if (arts.size >= 4) {
                Column {
                    arts.chunked(2).forEach { row -> Row { row.forEach { Artwork(it, 75.dp, corner = 0.dp) } } }
                }
                Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color.Transparent, Neon.Bg.copy(alpha = 0.85f)))))
            }
            Text(Genres.icon(genre), fontSize = 22.sp, color = Neon.Text, modifier = Modifier.align(Alignment.TopStart).padding(10.dp))
            Column(Modifier.align(Alignment.BottomStart).padding(10.dp)) {
                HudLabel("F&F MIX", Neon.Text.copy(alpha = 0.8f))
                Text(genre, color = Neon.Text, fontWeight = FontWeight.Black, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("${tracks.size} lagu · acak", color = Neon.Dim, fontSize = 12.sp)
    }
}

@Composable
private fun GenreCard(genre: String, count: Int, modifier: Modifier, onClick: () -> Unit) {
    val c = genreColor(genre)
    Box(
        modifier
            .height(84.dp)
            .clip(HudShape(10.dp))
            .background(Brush.linearGradient(listOf(c.copy(alpha = 0.9f), c.copy(alpha = 0.35f))))
            .clickable(onClick = onClick)
            .padding(12.dp),
    ) {
        Text(genre, color = Color.White, fontWeight = FontWeight.Black, fontSize = 16.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        Text(Genres.icon(genre), fontSize = 30.sp, color = Color.White.copy(alpha = 0.85f), modifier = Modifier.align(Alignment.BottomEnd))
        Text(if (count > 0) "$count lagu" else "cari", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp, fontFamily = FontFamily.Monospace, modifier = Modifier.align(Alignment.BottomStart))
    }
}

@Composable
private fun EmptyHome(onSearch: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Image(
            painterResource(R.drawable.ffg_logo), null, contentScale = ContentScale.Crop,
            modifier = Modifier.size(160.dp).clip(HudShape(24.dp)).border(2.dp, Neon.Cyan, HudShape(24.dp)),
        )
        Text("Selamat datang di F&F Grooves", color = Neon.Text, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        Text("Cari lagu, unduh, dan semuanya akan dikelompokkan otomatis per genre & artis.", color = Neon.Dim, fontSize = 13.sp)
        Row(
            Modifier.clip(HudShape(10.dp)).background(Neon.accent).clickable(onClick = onSearch).padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.Search, null, tint = Neon.Bg)
            Spacer(Modifier.width(6.dp))
            Text("Mulai cari lagu", color = Neon.Bg, fontWeight = FontWeight.Bold)
        }
    }
}
