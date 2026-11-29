package com.permata.sinemabebas.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.permata.sinemabebas.data.LiveTv
import com.permata.sinemabebas.data.PlayItem

/** Live TV: free channels grouped by genre, country and language. */
@Composable
fun LiveScreen(onPlay: (List<PlayItem>, Int) -> Unit) {
    var groupIndex by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("") }
    var channels by remember { mutableStateOf<List<LiveTv.Channel>>(emptyList()) }
    var loading by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var attempt by remember { mutableIntStateOf(0) }
    val group = LiveTv.groups[groupIndex]

    LaunchedEffect(group.key, attempt) {
        loading = true; error = null
        runCatching { LiveTv.channels(group) }
            .onSuccess { channels = it }
            .onFailure { error = it.message ?: "Error"; channels = emptyList() }
        loading = false
    }

    val shown = remember(channels, filter) {
        if (filter.isBlank()) channels else channels.filter { it.name.contains(filter.trim(), ignoreCase = true) }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.padding(start = 16.dp, top = 14.dp, end = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("TV Live", fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Box(Modifier.clip(RoundedCornerShape(6.dp)).background(Accent).padding(horizontal = 8.dp, vertical = 2.dp)) {
                Text("● LIVE", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(LiveTv.groups.size) { i ->
                FilterChip(
                    selected = i == groupIndex,
                    onClick = { groupIndex = i },
                    label = { Text(LiveTv.groups[i].label) },
                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = Accent, selectedLabelColor = Color.White),
                )
            }
        }
        OutlinedTextField(
            value = filter, onValueChange = { filter = it }, singleLine = true,
            leadingIcon = { Icon(Icons.Default.Search, null) },
            placeholder = { Text("Cari saluran di ${group.label}…") },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        )
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Accent) }
            error != null -> Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("Gagal memuat saluran: $error")
                TextButton(onClick = { attempt++ }) { Text("Coba lagi") }
            }
            else -> {
                Text(
                    "${shown.size} saluran • sebagian bisa offline atau dibatasi wilayah",
                    fontSize = 11.sp, color = Color.White.copy(alpha = .5f),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(104.dp),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    itemsIndexed(shown, key = { i, c -> "$i${c.url}" }) { i, c ->
                        ChannelCard(c) {
                            // Pass nearby channels so next/previous zaps between them
                            // (a window keeps the Intent well under Android's size limit).
                            val from = (i - 100).coerceAtLeast(0)
                            val to = (i + 100).coerceAtMost(shown.size)
                            onPlay(shown.subList(from, to).map { PlayItem(it.name, it.url) }, i - from)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChannelCard(c: LiveTv.Channel, onClick: () -> Unit) {
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).background(Surface).clickable(onClick = onClick).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(8.dp)).background(Color(0xFF2A2A33)),
            contentAlignment = Alignment.Center,
        ) {
            if (c.logo.isNotBlank()) {
                AsyncImage(c.logo, c.name, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp))
            } else {
                Text(c.name.take(2).uppercase(), fontWeight = FontWeight.Black, fontSize = 22.sp, color = Accent)
            }
        }
        Text(
            c.name, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
            fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp),
        )
    }
}
