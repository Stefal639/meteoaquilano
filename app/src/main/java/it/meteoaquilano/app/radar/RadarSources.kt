package it.meteoaquilano.app.radar

/**
 * Mappe radar, satellite e sinottiche mostrate nella home del sito.
 * Per aggiungere/rimuovere una mappa basta modificare questo elenco.
 */
data class RadarImage(
    val title: String,
    val description: String,
    val source: String,
    val url: String,
)

object RadarSources {
    val all = listOf(
        RadarImage(
            title = "Radar precipitazioni – Centro Italia",
            description = "Ultima immagine radar sul Centro Italia",
            source = "Meteociel",
            url = "https://meteociel.fr/cartes_obs/radar/lastradar_it_c.gif",
        ),
        RadarImage(
            title = "Radar precipitazioni – Italia",
            description = "Ultima immagine radar nazionale",
            source = "Meteociel",
            url = "https://meteociel.fr/cartes_obs/radar/lastradar_it.gif",
        ),
        RadarImage(
            title = "Satellite – Italia",
            description = "Animazione visibile/infrarosso (MTG)",
            source = "Meteociel",
            url = "https://modeles20.meteociel.fr/satellite/animsatsandvisirmtgit.gif",
        ),
        RadarImage(
            title = "Satellite – Europa",
            description = "Animazione visibile/infrarosso (MTG)",
            source = "Meteociel",
            url = "https://modeles20.meteociel.fr/satellite/animsatsandvisirmtgeu.gif",
        ),
        RadarImage(
            title = "Sinottica – Pressione e geopotenziale",
            description = "Analisi su scala europea (modello GEM)",
            source = "Meteocentre",
            url = "https://meteocentre.com/analysis/cmc/gem_eur/PNGZ.27.gif",
        ),
        RadarImage(
            title = "Sinottica – Temperatura a 850 hPa",
            description = "Analisi su scala europea (modello GEM)",
            source = "Meteocentre",
            url = "https://meteocentre.com/analysis/cmc/gem_eur/TT850.27.gif",
        ),
    )
}

/** Aggiunge un parametro che cambia ogni [periodMs] per forzare l'aggiornamento delle immagini. */
object CacheBuster {
    fun apply(url: String, stamp: Long): String {
        val sep = if ('?' in url) '&' else '?'
        return "$url${sep}_ma=$stamp"
    }

    fun bucket(periodMs: Long = 5 * 60_000L) = System.currentTimeMillis() / periodMs
}
