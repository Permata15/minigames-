package com.permata.neonamp.data

import org.junit.Assert.assertEquals
import org.junit.Test

/** Uji pengelompokan otomatis genre & jenis dengan contoh judul nyata. */
class GenresTest {
    private fun check(title: String, artist: String, minutes: Long, genre: String, type: String? = null, category: String? = null) {
        val r = Genres.classify(title, artist, minutes * 60_000, category)
        assertEquals("genre untuk \"$title\"", genre, r.genre)
        if (type != null) assertEquals("jenis untuk \"$title\"", type, r.type)
    }

    @Test fun religi() {
        check("Sholawat Nabi Merdu Penyejuk Hati", "Hadroh Channel", 5, "Religi", "Sholawat")
        check("Murottal Surah Al Kahfi Merdu", "Muzammil Hasballah", 18, "Religi", "Murottal / Tilawah")
        check("Kajian Islam: Sabar Menghadapi Ujian", "Ustadz Adi Hidayat Official", 62, "Religi", "Ceramah / Kajian")
        check("What A Beautiful Name (Live)", "Hillsong Worship", 6, "Religi", "Rohani / Worship")
        check("Maher Zain - Rahmatun Lil'Alameen", "Awakening Music", 5, "Religi")
        check("Dzikir Pagi Al Ma'tsurat", "Dakwah TV", 12, "Religi", "Doa / Dzikir")
    }

    @Test fun podcast() {
        check("Close The Door Eps 120 - Bahas Bisnis", "Deddy Corbuzier", 75, "Podcast", category = "People & Blogs")
        check("Malam Mencekam - Cerita Horor Kisah Nyata", "Malam Mencekam", 50, "Podcast", "Cerita / Horor")
        check("Ngobrol Santai Soal Karier | PODCAST", "Kreatif Podcast", 45, "Podcast", "Talkshow")
        check("Kenapa Langit Biru? Penjelasan Lengkap", "Sains Channel", 40, "Podcast", category = "Education")
    }

    @Test fun musik() {
        check("Via Vallen - Sayang (Official Music Video)", "Via Vallen", 4, "Dangdut", "Original")
        check("NOAH - Separuh Aku (Live at Konser)", "NOAH", 5, "Rock", "Live")
        check("BLACKPINK - 'Pink Venom' M/V", "BLACKPINK", 3, "K-Pop")
        check("DJ Tiktok Viral Jedag Jedug Remix 2025", "DJ Channel", 4, "EDM / DJ", "Remix")
        check("Tulus - Hati-Hati di Jalan (Cover by Tami Aulia)", "Tami Aulia", 4, "Indie", "Cover")
        check("lofi hip hop radio - beats to relax/study to", "Lofi Girl", 60, "Lo-fi")
        check("Raisa - Kali Kedua (Official Music Video)", "Raisa", 4, "Pop")
        check("Taylor Swift - Anti-Hero", "Taylor Swift", 4, "Pop")
        check("Didi Kempot - Cidro", "Didi Kempot", 5, "Keroncong / Campursari")
        check("YOASOBI - Idol (Opening Anime)", "YOASOBI", 4, "J-Pop / Anime")
        check("Lagu Galau Slowed + Reverb", "Unknown", 3, "Pop", "Slowed / Sped Up", category = "Music")
    }

    @Test fun genreFile() {
        val r = Genres.classify("Track 01", "Unknown Artist", 4 * 60_000, fileGenre = "dangdut")
        assertEquals("Dangdut", r.genre)
        assertEquals("Shoegaze", Genres.classify("Track 02", "X", 4 * 60_000, fileGenre = "shoegaze").genre)
    }
}
