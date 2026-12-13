package com.permata.neonamp.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Uji pengelompokan artis otomatis. */
class ArtistsTest {
    private fun yt(title: String, channel: String) =
        Track("yt:x", title, channel, 200_000, null, Source.YOUTUBE)

    @Test fun dariJudul() {
        assertEquals(listOf("Raisa"), Artists.auto(yt("Raisa - Kali Kedua (Official Music Video)", "Raisa Andriana")))
        assertEquals(listOf("NOAH"), Artists.auto(yt("NOAH - Separuh Aku", "NOAH")))
    }

    @Test fun bersihkanChannel() {
        assertEquals(listOf("Via Vallen"), Artists.auto(yt("Sayang", "Via Vallen Official")))
        assertEquals(listOf("Taylor Swift"), Artists.auto(yt("Anti-Hero", "TaylorSwiftVEVO".let { "Taylor Swift VEVO" })))
        assertEquals(listOf("Tulus"), Artists.auto(yt("Hati-Hati di Jalan", "Tulus - Topic")))
    }

    @Test fun kolaborasi() {
        assertEquals(listOf("Mahalini", "Nuca"), Artists.auto(yt("Mahalini & Nuca - Aku Yang Salah", "Mahalini")))
        assertEquals(listOf("Ed Sheeran", "Justin Bieber"), Artists.auto(yt("Ed Sheeran - I Don't Care (feat. Justin Bieber)", "Ed Sheeran")))
    }

    @Test fun manualMenang() {
        val t = yt("Lagu Bagus", "Channel Random").copy(artistOverride = "Artis Pilihanku")
        assertEquals(listOf("Artis Pilihanku"), Artists.of(t, emptyMap()))
        assertEquals("Nama Baru", Artists.primary(yt("Raisa - X", "R"), mapOf("raisa" to "Nama Baru")))
    }
}
