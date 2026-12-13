package com.permata.neonamp.data

/**
 * Pengelompokan otomatis genre & jenis lagu dari judul, nama artis/channel, durasi,
 * serta kategori & tag YouTube. Hasilnya bisa diganti manual oleh pengguna.
 */
object Genres {
    const val RELIGI = "Religi"
    const val PODCAST = "Podcast"
    const val POP = "Pop"
    const val OTHER = "Lainnya"

    /** Urutan tampilan genre bawaan. */
    val ALL = listOf(
        POP, "Rock", "Dangdut", RELIGI, PODCAST, "K-Pop", "J-Pop / Anime", "EDM / DJ", "Hip-Hop",
        "R&B", "Jazz", "Indie", "Akustik", "Lo-fi", "Metal", "Reggae", "Keroncong / Campursari", "Klasik", OTHER,
    )

    /** Jenis per kelompok. */
    val MUSIC_TYPES = listOf("Original", "Cover", "Remix", "Live", "Akustik", "Instrumental", "Karaoke", "Slowed / Sped Up", "Mashup")
    val RELIGI_TYPES = listOf("Sholawat", "Murottal / Tilawah", "Nasyid", "Rohani / Worship", "Ceramah / Kajian", "Doa / Dzikir")
    val PODCAST_TYPES = listOf("Episode", "Talkshow", "Wawancara", "Cerita / Horor", "Edukasi")
    val ALL_TYPES = MUSIC_TYPES + RELIGI_TYPES + PODCAST_TYPES

    fun typesFor(genre: String?) = when (genre) {
        RELIGI -> RELIGI_TYPES + MUSIC_TYPES
        PODCAST -> PODCAST_TYPES
        else -> MUSIC_TYPES
    }

    /** Simbol kecil untuk tiap genre. */
    fun icon(genre: String?): String = when (genre) {
        RELIGI -> "☪"
        PODCAST -> "🎙"
        "Rock", "Metal" -> "⚡"
        "Dangdut", "Keroncong / Campursari" -> "🥁"
        "K-Pop", "J-Pop / Anime" -> "✦"
        "EDM / DJ" -> "◈"
        "Hip-Hop", "R&B" -> "♛"
        "Jazz", "Klasik" -> "♫"
        "Lo-fi", "Akustik", "Indie" -> "☾"
        "Reggae" -> "☀"
        else -> "♪"
    }

    private class Rule(val genre: String, val words: List<String>, val weight: Int = 2)

    // Kata kunci ditulis huruf kecil. Kata pendek diberi spasi/batas agar tidak salah cocok.
    private val religiWords = listOf(
        "sholawat", "shalawat", "salawat", "solawat", "sholawatan", "murottal", "murotal", "murrotal", "tilawah",
        "al-qur", "al qur", "alquran", "quran", "qur'an", "surah ", "surat al", "juz ", "ayat kursi", "nasyid",
        "nasheed", "qasidah", "qosidah", "hadroh", "hadrah", "habib ", "gus ", "ustadz", "ustad ", "ustazah",
        "kajian", "ceramah", "tausiyah", "tausiah", "pengajian", "dzikir", "zikir", "adzan", "azan", "doa ",
        "islami", "religi", "ramadhan", "ramadan", "maulid", "lagu islami", "maher zain", "sabyan", "opick",
        "aa gym", "haddad alwi", "veve zulfikar", "nissa sabyan", "rohani", "lagu rohani", "worship", "gospel",
        "pujian", "penyembahan", "hillsong", "jpcc", "true worshippers", "sari simorangkir",
        "kidung", "kristen", "katolik", "bhajan", "mantra", "dharma", "buddhis", "puja",
    )
    private val podcastWords = listOf(
        "podcast", "podkes", "close the door", " eps", "episode", " ep.", " ep ", "ngobrol", "obrolan", "talkshow",
        "talk show", "wawancara", "interview", "bincang", "diskusi", "q&a", "curhat", "deddy corbuzier",
        "raditya dika", "rintik sedu", "do you see what i see", "malam mencekam", "cerita horor", "kisah nyata",
        "edukasi", "penjelasan", "mengapa ", "kenapa ", "tips ", "joe rogan", "lex fridman",
    )
    private val rules = listOf(
        Rule("Dangdut", listOf("dangdut", "koplo", "rhoma irama", "via vallen", "nella kharisma", "happy asmara", "denny caknan", "ndx a.k.a", "jaranan", "elvy sukaesih", "inul", "lesti", "rita sugiarto", "evie tamala", "safira inema", "gerry mahesa", "om. ", "monata", "sagita", "new pallapa", "jandhut")),
        Rule("Keroncong / Campursari", listOf("keroncong", "campursari", "didi kempot", "langgam", "waljinah", "manthous")),
        Rule("K-Pop", listOf("kpop", "k-pop", "bts", "blackpink", "twice", "newjeans", "stray kids", "seventeen", "exo ", "aespa", "le sserafim", "itzy", "red velvet", "nct ", "txt ", "enhypen", "(g)i-dle", "jungkook", "jisoo", "rosé", "rose ", "jennie", "lisa ", "ive ", "bigbang", "iu ")),
        Rule("J-Pop / Anime", listOf("anime", "jpop", "j-pop", "yoasobi", "aimer", "lisa - ", "kenshi yonezu", "official髭男dism", "radwimps", "ado ", "opening", "ending theme", "ost anime", "naruto", "one piece", "vocaloid", "hatsune")),
        Rule("EDM / DJ", listOf("dj ", "edm", "remix", "breakbeat", "funkot", "jedag jedug", "slow bass", "alan walker", "marshmello", "avicii", "martin garrix", "tiesto", "skrillex", "house music", "trance", "dubstep", "mashup"), weight = 1),
        Rule("Lo-fi", listOf("lofi", "lo-fi", "lo fi", "chill beats", "study music", "beats to relax", "chillhop")),
        Rule("Akustik", listOf("acoustic", "akustik", "unplugged", "fingerstyle")),
        Rule("Hip-Hop", listOf("hip hop", "hiphop", "rap ", "rapper", "eminem", "drake", "kendrick", "travis scott", "kanye", "50 cent", "snoop", "young lex", "rich brian", "ramengvrl", "trap ")),
        Rule("R&B", listOf("r&b", "rnb", "the weeknd", "sza", "bruno mars", "usher", "beyonce", "rihanna", "afgan", "rendy pandugo")),
        Rule("Metal", listOf("metal", "metallica", "slipknot", "burgerkill", "seringai", "avenged sevenfold", "iron maiden", "deadsquad", "megadeth", "bring me the horizon", "deathcore")),
        Rule("Rock", listOf("rock", "noah ", "peterpan", "dewa 19", "dewa19", "slank", "jamrud", "/rif", "boomerang", "gigi ", "linkin park", "queen ", "nirvana", "guns n", "bon jovi", "coldplay", "muse ", "oasis", "radiohead", "green day", "the changcuters", "kotak ", "sheila on 7", "padi ", "ungu ", "naff", "armada", "st12", "kangen band", "wali band")),
        Rule("Jazz", listOf("jazz", "bossa", "swing", "smooth jazz", "frank sinatra", "norah jones", "michael bublé", "indra lesmana", "tompi")),
        Rule("Indie", listOf("indie", "hindia", ".feast", "feast ", "nadin amizah", "fourtwnty", "payung teduh", "efek rumah kaca", "pamungkas", "sal priadi", "barasuara", "danilla", "white shoes", "banda neira", "fiersa besari", "tulus", "kunto aji", "bernadya")),
        Rule("Reggae", listOf("reggae", "bob marley", "tony q", "souljah", "steven jam", "ska ", "shaggydog")),
        Rule("Klasik", listOf("mozart", "beethoven", "chopin", "bach ", "vivaldi", "tchaikovsky", "debussy", "symphony", "orchestra", "classical", "klasik", "piano sonata", "concerto")),
        Rule(POP, listOf("pop", "official music video", "taylor swift", "ed sheeran", "justin bieber", "ariana", "dua lipa", "olivia rodrigo", "raisa", "isyana", "rossa", "mahalini", "lyodra", "tiara andini", "judika", "anji", "andmesh", "ghea indrawari", "bunga citra", "agnez mo", "virgoun", "rizky febian", "yovie"), weight = 1),
    )

    private val patterns = java.util.concurrent.ConcurrentHashMap<String, Regex>()

    /**
     * Cocokkan kata kunci di awal kata (mis. "rap" tidak cocok di "trap").
     * Kata kunci yang diakhiri spasi harus utuh (mis. "ive " tidak cocok di "live").
     */
    private fun regexFor(kw: String): Regex = patterns.getOrPut(kw) {
        val core = Regex.escape(kw.trim())
        val end = if (kw.endsWith(" ")) "(?![\\p{L}\\p{N}])" else ""
        Regex("(?<![\\p{L}\\p{N}])$core$end")
    }

    private fun hasAny(text: String, words: List<String>) = words.count { regexFor(it).containsMatchIn(text) }

    data class Result(val genre: String, val type: String)

    /**
     * Tebak genre & jenis. [category] dan [tags] dari YouTube (boleh kosong);
     * [fileGenre] = genre bawaan file lagu di HP (bila ada).
     */
    fun classify(
        title: String,
        artist: String,
        durationMs: Long,
        category: String? = null,
        tags: List<String> = emptyList(),
        fileGenre: String? = null,
    ): Result {
        val t = " ${title.lowercase()} "
        val text = " ${title.lowercase()} ${artist.lowercase()} ${tags.joinToString(" ").lowercase()} ${fileGenre?.lowercase() ?: ""} "
        val cat = category?.lowercase() ?: ""
        val minutes = durationMs / 60000

        val religi = hasAny(text, religiWords)
        val podcast = hasAny(text, podcastWords)
        val musicScores = rules.associate { r -> r.genre to hasAny(text, r.words) * r.weight }
        val bestMusic = musicScores.maxByOrNull { it.value }?.takeIf { it.value > 0 }
        val musicCategory = cat == "music" || cat == "musik"

        val genre = when {
            // genre bawaan file (mis. "Dangdut", "Rock") diutamakan bila cocok dengan daftar
            fileGenre != null && ALL.any { it.equals(fileGenre.trim(), true) } -> ALL.first { it.equals(fileGenre.trim(), true) }
            religi >= 1 && religi >= podcast -> RELIGI
            podcast >= 2 || (podcast >= 1 && minutes >= 15) -> PODCAST
            // video panjang non-musik tanpa kata kunci musik → kemungkinan podcast/obrolan
            !musicCategory && minutes >= 25 && bestMusic == null && cat.isNotEmpty() -> PODCAST
            bestMusic != null -> bestMusic.key
            fileGenre?.isNotBlank() == true -> normalizeCustom(fileGenre)
            musicCategory || minutes in 1..12 -> POP
            else -> OTHER
        }

        val type = when (genre) {
            RELIGI -> when {
                hasAny(t, listOf("sholawat", "shalawat", "salawat", "solawat", "hadroh", "hadrah", "qasidah", "qosidah", "maulid")) > 0 -> "Sholawat"
                hasAny(t, listOf("murottal", "murotal", "murrotal", "tilawah", "surah ", "surat al", "juz ", "qur", "alquran", "quran", "ayat")) > 0 -> "Murottal / Tilawah"
                hasAny(t, listOf("kajian", "ceramah", "tausiyah", "tausiah", "pengajian", "khutbah", "ustadz", "ustad ")) > 0 || minutes >= 20 -> "Ceramah / Kajian"
                hasAny(t, listOf("dzikir", "zikir", "doa ", "adzan", "azan", "asmaul")) > 0 -> "Doa / Dzikir"
                hasAny(text, listOf("rohani", "worship", "gospel", "pujian", "penyembahan", "kidung", "hillsong", "jpcc")) > 0 -> "Rohani / Worship"
                hasAny(t, listOf("nasyid", "nasheed")) > 0 -> "Nasyid"
                else -> musicType(t)
            }
            PODCAST -> when {
                hasAny(t, listOf("horor", "horror", "mistis", "seram", "kisah nyata", "cerita")) > 0 -> "Cerita / Horor"
                hasAny(t, listOf("interview", "wawancara", "bersama ", "with ", " ft ", "feat")) > 0 -> "Wawancara"
                hasAny(t, listOf("talkshow", "talk show", "ngobrol", "obrolan", "bincang")) > 0 -> "Talkshow"
                hasAny(t, listOf("edukasi", "penjelasan", "belajar", "tips", "cara ", "mengapa", "kenapa")) > 0 -> "Edukasi"
                else -> "Episode"
            }
            else -> musicType(t)
        }
        return Result(genre, type)
    }

    private fun musicType(t: String): String = when {
        hasAny(t, listOf("karaoke", "minus one", "lirik tanpa vokal")) > 0 -> "Karaoke"
        hasAny(t, listOf("instrumental", "instrument", "piano version", "backsound")) > 0 -> "Instrumental"
        hasAny(t, listOf("slowed", "reverb", "sped up", "speed up", "nightcore")) > 0 -> "Slowed / Sped Up"
        hasAny(t, listOf("mashup", "medley")) > 0 -> "Mashup"
        hasAny(t, listOf("remix", " dj ", "(dj", "dj ", "bootleg", "edit)")) > 0 -> "Remix"
        hasAny(t, listOf("cover", "cov.", "versi ")) > 0 -> "Cover"
        hasAny(t, listOf("acoustic", "akustik", "unplugged")) > 0 -> "Akustik"
        hasAny(t, listOf(" live", "(live", "konser", "concert", "live at", "live in")) > 0 -> "Live"
        else -> "Original"
    }

    /** Rapikan nama genre buatan sendiri / dari file (huruf kapital di awal kata). */
    fun normalizeCustom(name: String): String =
        name.trim().split(Regex("\\s+")).joinToString(" ") { w -> w.lowercase().replaceFirstChar { it.uppercase() } }

    /** Pakai ejaan genre bawaan bila cocok, selain itu rapikan sebagai genre buatan sendiri. */
    fun normalizeKnown(name: String): String = ALL.firstOrNull { it.equals(name.trim(), true) } ?: normalizeCustom(name)

    /** Tempelkan hasil tebakan ke lagu, kecuali bila sudah diatur manual. */
    fun applyAuto(track: Track, category: String? = null, tags: List<String> = emptyList(), fileGenre: String? = null): Track {
        if (track.genreManual) return track
        val r = classify(track.title, track.artist, track.durationMs, category, tags, fileGenre)
        return track.copy(genre = r.genre, songType = r.type)
    }
}
