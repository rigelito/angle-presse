package com.example.data

import com.example.R
import com.example.model.CountryEdition
import com.example.model.MediaLink
import com.example.model.NewsCluster
import com.example.model.ReadingLanguage

object AngleSampleCatalog {
  /** 23 supported country editions selectable by flag. */
  val countries: List<CountryEdition> = listOf(
    CountryEdition("FR", "🇫🇷", "France", "Europe"),
    CountryEdition("BE", "🇧🇪", "Belgique", "Europe"),
    CountryEdition("CH", "🇨🇭", "Suisse", "Europe"),
    CountryEdition("DE", "🇩🇪", "Allemagne", "Europe"),
    CountryEdition("ES", "🇪🇸", "Espagne", "Europe"),
    CountryEdition("IT", "🇮🇹", "Italie", "Europe"),
    CountryEdition("PT", "🇵🇹", "Portugal", "Europe"),
    CountryEdition("GB", "🇬🇧", "Royaume-Uni", "Europe"),
    CountryEdition("IE", "🇮🇪", "Irlande", "Europe"),
    CountryEdition("NL", "🇳🇱", "Pays-Bas", "Europe"),
    CountryEdition("SE", "🇸🇪", "Suède", "Europe"),
    CountryEdition("NO", "🇳🇴", "Norvège", "Europe"),
    CountryEdition("PL", "🇵🇱", "Pologne", "Europe"),
    CountryEdition("CA", "🇨🇦", "Canada", "Amériques"),
    CountryEdition("US", "🇺🇸", "États-Unis", "Amériques"),
    CountryEdition("MX", "🇲🇽", "Mexique", "Amériques"),
    CountryEdition("BR", "🇧🇷", "Brésil", "Amériques"),
    CountryEdition("AR", "🇦🇷", "Argentine", "Amériques"),
    CountryEdition("MA", "🇲🇦", "Maroc", "Afrique"),
    CountryEdition("SN", "🇸🇳", "Sénégal", "Afrique"),
    CountryEdition("JP", "🇯🇵", "Japon", "Asie-Pacifique"),
    CountryEdition("KR", "🇰🇷", "Corée du Sud", "Asie-Pacifique"),
    CountryEdition("AU", "🇦🇺", "Australie", "Asie-Pacifique"),
  )

  val readingLanguages: List<ReadingLanguage> = listOf(
    ReadingLanguage("fr", "Français", "FR"),
    ReadingLanguage("en", "English", "EN"),
    ReadingLanguage("es", "Español", "ES"),
    ReadingLanguage("de", "Deutsch", "DE"),
    ReadingLanguage("it", "Italiano", "IT"),
    ReadingLanguage("pt", "Português", "PT"),
  )

  val stories: List<NewsCluster> = listOf(
    NewsCluster(
      id = "north-sea-grid-2026",
      title = "Mer du Nord : neuf pays s’accordent sur l’interconnexion des parcs éoliens offshore",
      category = "Énergie & Europe",
      dateIso = "2026-12-19",
      dateLabel = "19 déc. 2026",
      editionCode = "FR",
      isUnderreported = false,
      isForYou = true,
      imageRes = R.drawable.img_news_energy_1797806488530,
      imageCredit = "Illustration éditoriale Angle · Sous-station côtière",
      summary = "Les ministres de l’Énergie de neuf États riverains de la mer du Nord ont signé un cadre commun de raccordement pour partager la production éolienne en mer d’ici 2032. Le texte prévoit un partage des coûts de câbles sous-marins et des règles de priorité en cas de pic de consommation hivernal. Les modalités d’indemnisation des opérateurs en cas de congestion restent renvoyées à des négociations bilatérales prévues au printemps.",
      sourceCount = 6,
      mediaLinks = listOf(
        MediaLink("Reuters", "https://www.reuters.com/business/energy/", "Agence"),
        MediaLink("Le Monde", "https://www.lemonde.fr/energies/", "Quotidien"),
        MediaLink("DW", "https://www.dw.com/en/energy/t-19061108", "Média public"),
        MediaLink("Commission européenne", "https://energy.ec.europa.eu/index_en", "Document officiel"),
      ),
      titlesByLang = mapOf(
        "en" to "North Sea: nine countries agree on shared offshore wind grid connections",
        "es" to "Mar del Norte: nueve países acuerdan la interconexión de parques eólicos marinos",
        "de" to "Nordsee: Neun Staaten einigen sich auf gemeinsame Offshore-Wind-Netzkopplung",
      ),
      summariesByLang = mapOf(
        "en" to "Energy ministers from nine North Sea nations signed a joint interconnection framework to share offshore wind output by 2032. It establishes subsea cable cost-sharing and winter peak rules, while leaving congestion compensation to bilateral talks next spring.",
        "es" to "Los ministros de Energía de nueve países del mar del Norte firmaron un marco común de conexión eólica marina para 2032. El acuerdo reparte los costes de cableado submarino y deja las compensaciones por congestión para primavera.",
        "de" to "Energieminister aus neun Nordsee-Anrainerstaaten haben einen gemeinsamen Rahmen für Offshore-Wind-Verbindungen bis 2032 unterzeichnet. Kosten für Seekabel werden geteilt; Ausgleichsregeln bei Netzengpässen folgen im Frühjahr.",
      ),
    ),
    NewsCluster(
      id = "alpine-night-rail-2026",
      title = "Liaison ferroviaire alpine : le calendrier des travaux retardé par de nouvelles études hydrologiques",
      category = "Transports",
      dateIso = "2026-12-18",
      dateLabel = "18 déc. 2026",
      editionCode = "CH",
      isUnderreported = true,
      isForYou = true,
      imageRes = R.drawable.img_news_transit_1797806488425,
      imageCredit = "Illustration éditoriale Angle · Viaduc alpin",
      summary = "Un rapport d’expertise commandé par les autorités régionales signale un écoulement d’eau souterraine plus élevé que prévu sur deux tronçons d’accès ferroviaires. L’opérateur confirme le décalage de l’appel d’offres de neuf mois tout en maintenant l’enveloppe budgétaire provisoire. Plusieurs élus locaux réclament la publication intégrale des relevés piézométriques avant tout vote de crédit complémentaire.",
      sourceCount = 3,
      mediaLinks = listOf(
        MediaLink("RTS Info", "https://www.rts.ch/info/", "Média public"),
        MediaLink("AP News", "https://apnews.com/hub/europe", "Agence"),
        MediaLink("OFEV Suisse", "https://www.bafu.admin.ch/bafu/en/home.html", "Institution"),
      ),
      titlesByLang = mapOf(
        "en" to "Alpine rail link: construction schedule delayed by new hydrological surveys",
        "es" to "Enlace ferroviario alpino: retraso en el calendario por nuevos estudios hidrológicos",
        "de" to "Alpenbahnverbindung: Neue hydrologische Studien verzögern den Bauzeitplan",
      ),
      summariesByLang = mapOf(
        "en" to "An expert review commissioned by regional authorities found higher groundwater flow along two rail access segments. The operator confirms a nine-month tender delay while holding the provisional budget, as local lawmakers request full survey data.",
      ),
    ),
    NewsCluster(
      id = "arctic-buoy-network-2026",
      title = "Océanographie : mise en réseau de 48 bouées autonomes pour affiner les prévisions côtières",
      category = "Science & Climat",
      dateIso = "2026-12-17",
      dateLabel = "17 déc. 2026",
      editionCode = "NO",
      isUnderreported = true,
      isForYou = false,
      imageRes = R.drawable.img_news_science_1797806489392,
      imageCredit = "Illustration éditoriale Angle · Navire océanographique",
      summary = "Quatre instituts marins publics ont achevé le déploiement d’un maillage de 48 bouées dérivantes capables de transmettre en continu température et salinité de surface. Les données brutes seront publiées en libre accès sous licence scientifique ouverte pour les services météo nationaux. Le financement au-delà de 2029 dépend toutefois d’un renouvellement intergouvernemental.",
      sourceCount = 2,
      mediaLinks = listOf(
        MediaLink("NRK", "https://www.nrk.no/", "Média public"),
        MediaLink("NOAA / OMM", "https://public.wmo.int/", "Organisation"),
      ),
      titlesByLang = mapOf(
        "en" to "Oceanography: 48 autonomous buoys linked to sharpen coastal weather forecasts",
        "es" to "Oceanografía: 48 boyas autónomas en red para afinar la previsión costera",
        "de" to "Ozeanografie: 48 autonome Bojen vernetzen sich für präzisere Küstenprognosen",
      ),
      summariesByLang = mapOf(
        "en" to "Four public marine institutes completed a network of 48 drifting buoys transmitting real-time surface temperature and salinity. Raw datasets will be published openly for national weather services, though funding past 2029 awaits renewal.",
      ),
    ),
    NewsCluster(
      id = "fr-municipal-water-meters-2026",
      title = "Gestion de l’eau : plusieurs métropoles publient le bilan annuel des fuites sur les réseaux",
      category = "Environnement",
      dateIso = "2026-12-16",
      dateLabel = "16 déc. 2026",
      editionCode = "FR",
      isUnderreported = true,
      isForYou = true,
      imageRes = R.drawable.img_news_science_1797806489392,
      imageCredit = "Illustration éditoriale Angle · Surveillance hydrologique",
      summary = "Les rapports annuels publiés cette semaine montrent un taux de perte stable autour de 18 % en moyenne sur les réseaux analysés, avec des écarts marqués entre quartiers anciens et secteurs renouvelés. Les collectivités invoquent le coût du génie civil et la hausse des taux d’emprunt pour expliquer la lenteur du renouvellement des canalisations.",
      sourceCount = 4,
      mediaLinks = listOf(
        MediaLink("Franceinfo", "https://www.francetvinfo.fr/", "Média public"),
        MediaLink("Observatoire Sispea", "https://www.services.eaufrance.fr/", "Données publiques"),
        MediaLink("Le Monde", "https://www.lemonde.fr/planete/", "Quotidien"),
      ),
      titlesByLang = mapOf(
        "en" to "Water networks: several cities publish annual pipe leakage reports",
      ),
    ),
    NewsCluster(
      id = "de-regional-grid-storage-2026",
      title = "Batteries industrielles : les demandes de raccordement bondissent auprès des gestionnaires régionaux",
      category = "Économie",
      dateIso = "2026-12-19",
      dateLabel = "19 déc. 2026",
      editionCode = "DE",
      isUnderreported = false,
      isForYou = false,
      imageRes = R.drawable.img_news_energy_1797806488530,
      imageCredit = "Illustration éditoriale Angle · Infrastructure électrique",
      summary = "Les opérateurs régionaux de distribution rapportent une forte hausse des dossiers de batteries stationnaires destinées à lisser la production solaire. Les délais d’instruction atteignent jusqu’à deux ans dans certains arrondissements, poussant le régulateur à préparer des règles de file d’attente communes.",
      sourceCount = 5,
      mediaLinks = listOf(
        MediaLink("Tagesschau", "https://www.tagesschau.de/", "Média public"),
        MediaLink("Reuters", "https://www.reuters.com/world/europe/", "Agence"),
        MediaLink("Bundesnetzagentur", "https://www.bundesnetzagentur.de/EN/", "Régulateur"),
      ),
      titlesByLang = mapOf(
        "en" to "Grid storage: connection requests surge across regional power operators",
      ),
    ),
  )

  fun countryByCode(code: String): CountryEdition =
    countries.firstOrNull { it.code == code } ?: countries.first()

  fun languageByCode(code: String): ReadingLanguage =
    readingLanguages.firstOrNull { it.code == code } ?: readingLanguages.first()
}
