package com.permata.neonamp.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Riwayat putar (untuk "Baru diputar" & "Paling sering diputar" di Beranda). */
class History(context: Context) {
    data class Entry(val track: Track, val plays: Int, val lastAt: Long)

    private val file = File(context.filesDir, "history.json")
    private val _entries = MutableStateFlow(load())
    val entries: StateFlow<List<Entry>> = _entries.asStateFlow()

    private fun load(): List<Entry> = runCatching {
        val arr = JSONArray(file.readText())
        (0 until arr.length()).map { i ->
            val o = arr.getJSONObject(i)
            Entry(Track.fromJson(o.getJSONObject("t")), o.optInt("n", 1), o.optLong("at"))
        }
    }.getOrDefault(emptyList())

    private fun save(list: List<Entry>) = runCatching {
        val arr = JSONArray()
        list.forEach { arr.put(JSONObject().put("t", it.track.toJson()).put("n", it.plays).put("at", it.lastAt)) }
        file.writeText(arr.toString())
    }

    fun record(track: Track) {
        val now = System.currentTimeMillis()
        val old = _entries.value
        val prev = old.firstOrNull { it.track.id == track.id }
        val entry = Entry(track.copy(wantVideo = false), (prev?.plays ?: 0) + 1, now)
        val list = (listOf(entry) + old.filterNot { it.track.id == track.id }).take(60)
        _entries.value = list
        save(list)
    }
}
