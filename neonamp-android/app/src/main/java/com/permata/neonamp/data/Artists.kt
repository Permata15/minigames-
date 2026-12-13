package com.permata.neonamp.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONObject
import java.io.File

/**
 * Pengelompokan artis otomatis: nama diambil dari judul ("Artis - Lagu") atau nama channel
 * yang dibersihkan ("… Official", "VEVO", "- Topic"), kolaborasi dipecah (feat., &, x, ,).
 * Manual: ganti artis per lagu (Track.artistOverride) atau ganti nama/gabungkan artis (alias).
 */
object Artists {
    private val noise = Regex(
        """(?i)\s*(official( music)?( channel)?|vevo|- topic|music|channel|tv|records?|entertainment|\bid\b)\s*$"""
    )
    private val splitter = Regex("""(?i)\s*(?:\bfeat\.?|\bft\.?|\bfeaturing\b|\bwith\b|&|\bx\b|,|\band\b|\bdan\b)\s*""")

    fun cleanChannel(name: String): String {
        var n = name.trim()
        repeat(3) { n = n.replace(noise, "").trim() }
        // "RaisaVEVO" → "Raisa"
        n = n.replace(Regex("(?i)vevo$"), "").trim()
        return n
    }

    /** Nama artis otomatis (utama dulu, lalu kolaborator). */
    fun auto(track: Track): List<String> {
        val dash = Regex("""\s+[-–—]\s+""").find(track.title)
        val fromTitle = dash?.let { track.title.substring(0, it.range.first).trim() }
            ?.takeIf { it.length in 2..60 && !it.contains("(") }
        val raw = when {
            track.source == Source.LOCAL -> track.artist
            fromTitle != null -> fromTitle
            else -> cleanChannel(track.artist)
        }
        val names = raw.split(splitter).map { it.trim().trim('"', '\'') }.filter { it.length >= 2 }
        // Kolaborator di judul: "(feat. X)" / "ft. X"
        val featured = Regex("""(?i)\((?:feat\.?|ft\.?)\s*([^)]+)\)""").find(track.title)?.groupValues?.get(1)
            ?.split(splitter)?.map { it.trim() }?.filter { it.length >= 2 } ?: emptyList()
        return (names + featured).map(::prettify).distinctBy { it.lowercase() }.ifEmpty { listOf("Tanpa artis") }
    }

    private fun prettify(n: String): String =
        if (n == n.lowercase()) n.split(" ").joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } } else n

    // ---------- alias (ganti nama / gabungkan) ----------
    private lateinit var file: File
    private val _alias = MutableStateFlow<Map<String, String>>(emptyMap())
    val alias: StateFlow<Map<String, String>> = _alias.asStateFlow()

    fun init(context: Context) {
        file = File(context.filesDir, "artist_alias.json")
        _alias.value = runCatching {
            val o = JSONObject(file.readText()); o.keys().asSequence().associateWith { o.getString(it) }
        }.getOrDefault(emptyMap())
    }

    /** Ganti nama artis [from] menjadi [to] di semua lagu (sama dengan nama yang sudah ada = gabungkan). */
    fun rename(from: String, to: String) {
        val target = to.trim().ifBlank { return }
        val m = _alias.value.toMutableMap()
        // arahkan juga alias lama yang menunjuk ke [from]
        m.keys.filter { m[it].equals(from, true) }.forEach { m[it] = target }
        m[from.lowercase()] = target
        if (target.lowercase() != from.lowercase()) m.remove(target.lowercase())
        _alias.value = m
        runCatching { file.writeText(JSONObject(m as Map<*, *>).toString()) }
    }

    /** Artis final sebuah lagu (manual > otomatis), setelah alias diterapkan. */
    fun of(track: Track, alias: Map<String, String> = _alias.value): List<String> {
        val base = track.artistOverride?.let { listOf(it) } ?: auto(track)
        return base.map { alias[it.lowercase()] ?: it }.distinctBy { it.lowercase() }
    }

    fun primary(track: Track, alias: Map<String, String> = _alias.value) = of(track, alias).first()
}
