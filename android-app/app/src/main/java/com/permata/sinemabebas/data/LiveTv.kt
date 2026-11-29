package com.permata.sinemabebas.data

/**
 * Free live channels from iptv-org (github.com/iptv-org/iptv): a community index of
 * publicly available streams such as Pluto TV, Plex, Samsung TV Plus and public broadcasters.
 */
object LiveTv {
    data class Group(val key: String, val label: String, val url: String)
    data class Channel(val name: String, val url: String, val logo: String, val group: String)

    private const val BASE = "https://iptv-org.github.io/iptv/"

    val groups = listOf(
        Group("movies", "Film", BASE + "categories/movies.m3u"),
        Group("series", "Serial", BASE + "categories/series.m3u"),
        Group("id", "Indonesia", BASE + "countries/id.m3u"),
        Group("animation", "Animasi", BASE + "categories/animation.m3u"),
        Group("kids", "Anak", BASE + "categories/kids.m3u"),
        Group("documentary", "Dokumenter", BASE + "categories/documentary.m3u"),
        Group("entertainment", "Hiburan", BASE + "categories/entertainment.m3u"),
        Group("classic", "Klasik", BASE + "categories/classic.m3u"),
        Group("deu", "Bahasa Jerman", BASE + "languages/deu.m3u"),
        Group("eng", "Bahasa Inggris", BASE + "languages/eng.m3u"),
    )

    private val cache = HashMap<String, List<Channel>>()

    suspend fun channels(group: Group): List<Channel> {
        cache[group.key]?.let { return it }
        val list = parse(Http.get(group.url))
        cache[group.key] = list
        return list
    }

    private val attr = Regex("""([\w-]+)="([^"]*)"""")

    fun parse(text: String): List<Channel> {
        val out = ArrayList<Channel>()
        var info: String? = null
        for (raw in text.lineSequence()) {
            val line = raw.trim()
            when {
                line.startsWith("#EXTINF", true) -> info = line
                line.isEmpty() || line.startsWith("#") -> Unit
                info != null -> {
                    val attrs = attr.findAll(info).associate { it.groupValues[1] to it.groupValues[2] }
                    val name = info.substringAfterLast(',').trim()
                        .replace(Regex("""\s*\((\d{3,4}p|Geo-blocked|Not 24/7)\)"""), "").trim()
                    out += Channel(
                        name = name.ifEmpty { "Saluran" },
                        url = line,
                        logo = attrs["tvg-logo"].orEmpty(),
                        group = attrs["group-title"].orEmpty().replace(";", " • "),
                    )
                    info = null
                }
            }
        }
        return out
    }
}
