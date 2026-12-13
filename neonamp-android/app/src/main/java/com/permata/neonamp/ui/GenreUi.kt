package com.permata.neonamp.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.permata.neonamp.data.Genres
import com.permata.neonamp.data.Track

/** Warna khas tiap genre (mengikuti tema aktif). */
fun genreColor(genre: String?): Color = when (genre) {
    Genres.RELIGI -> Neon.Lime
    Genres.PODCAST -> Neon.Magenta
    null, Genres.OTHER -> Neon.Dim
    else -> if ((genre.hashCode() and 1) == 0) Neon.Cyan else Neon.Violet
}

/** Buka halaman genre (disediakan oleh layar utama). */
val LocalOpenGenre = androidx.compose.runtime.staticCompositionLocalOf<(String) -> Unit> { {} }

/** Label kecil genre · jenis di daftar lagu. Ketuk untuk pindah ke halaman genre-nya. */
@Composable
fun GenreTag(track: Track) {
    val open = LocalOpenGenre.current
    val g = track.genre ?: return
    val c = genreColor(g)
    val label = buildString {
        append(Genres.icon(g)); append(' '); append(g.uppercase())
        track.songType?.takeIf { it != "Original" && it != "Episode" }?.let { append(" · "); append(it.uppercase()) }
        if (track.genreManual) append(" ✎")
    }
    Text(
        label, color = c, fontSize = 9.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold,
        maxLines = 1, overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .padding(end = 6.dp)
            .clip(HudShape(4.dp))
            .clickable { open(g) }
            .border(1.dp, c.copy(alpha = 0.5f), HudShape(4.dp))
            .padding(horizontal = 4.dp, vertical = 1.dp),
    )
}

/** Atur genre & jenis secara manual (atau kembalikan ke otomatis). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GenreDialog(
    track: Track,
    knownGenres: List<String>,
    onSave: (genre: String, type: String?) -> Unit,
    onAuto: () -> Unit,
    onDismiss: () -> Unit,
) {
    var genre by remember { mutableStateOf(track.genre ?: Genres.POP) }
    var type by remember { mutableStateOf(track.songType) }
    var custom by remember { mutableStateOf("") }
    val options = (Genres.ALL + knownGenres).distinct()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Neon.Panel,
        title = {
            Column {
                HudLabel("ATUR GENRE & JENIS", Neon.Cyan)
                Text(track.title, color = Neon.Text, fontSize = 15.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        text = {
            Column(
                Modifier.heightIn(max = 460.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HudLabel("GENRE" + if (track.genreManual) " · DIATUR MANUAL" else " · TEBAKAN OTOMATIS")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    options.forEach { g ->
                        HudChip("${Genres.icon(g)} ${g.uppercase()}", g == genre && custom.isBlank(), {
                            genre = g; custom = ""
                            if (type != null && type !in Genres.typesFor(g)) type = Genres.typesFor(g).first()
                        })
                    }
                }
                OutlinedTextField(
                    value = custom, onValueChange = { custom = it.take(30) }, singleLine = true,
                    placeholder = { Text("Genre lain (ketik sendiri)…", color = Neon.Dim) },
                    shape = HudShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Neon.Cyan, unfocusedBorderColor = Neon.Line,
                        cursorColor = Neon.Cyan, focusedTextColor = Neon.Text, unfocusedTextColor = Neon.Text,
                    ),
                )
                HudLabel("JENIS")
                val chosen = custom.ifBlank { genre }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Genres.typesFor(chosen).forEach { t ->
                        HudChip(t.uppercase(), t == type, { type = if (type == t) null else t })
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(custom.ifBlank { genre }, type) }) { Text("Simpan", color = Neon.Cyan) }
        },
        dismissButton = {
            TextButton(onClick = onAuto) { Text("Kembali otomatis", color = Neon.Dim) }
        },
    )
}
