package pl.nes0x.taskerislandintegration.builder

import android.content.Context
import java.text.Normalizer
import java.util.Locale

internal data class MaterialGlyph(val codePoint: Int, val names: List<String>) {
    val glyph: String get() = String(Character.toChars(codePoint))
    val label: String = names.first().replace('_', ' ').replaceFirstChar { it.titlecase(Locale.ROOT) }
    val searchText: String = normalizedIconSearch(names.joinToString(" "))
}

private val accentMarks = Regex("\\p{M}+")
private val separators = Regex("[^a-z0-9]+")
private fun normalizedIconSearch(value: String): String =
    Normalizer.normalize(value.lowercase(Locale.ROOT).replace('ł', 'l'), Normalizer.Form.NFD)
        .replace(accentMarks, "")
        .replace(separators, " ")
        .trim()

// Official names and aliases remain searchable; add familiar Polish terms for common concepts.
private val polishIconTerms = mapOf(
    "alarm" to listOf("alarm", "notification"),
    "auto" to listOf("car", "directions car"),
    "autobus" to listOf("bus"),
    "bateria" to listOf("battery"),
    "blyskawica" to listOf("bolt", "flash", "electric"),
    "budzik" to listOf("alarm"),
    "chmura" to listOf("cloud"),
    "cich" to listOf("mute", "silent", "volume off"),
    "czas" to listOf("time", "timer", "clock"),
    "deszcz" to listOf("rain", "umbrella"),
    "dom" to listOf("home", "house"),
    "dzwiek" to listOf("audio", "sound", "volume"),
    "dzwonek" to listOf("notifications", "bell"),
    "flaga" to listOf("flag"),
    "glosnik" to listOf("speaker", "volume"),
    "gora" to listOf("mountain", "terrain", "up"),
    "gwiazda" to listOf("star"),
    "ikona" to listOf("image", "icon"),
    "kalendarz" to listOf("calendar", "event"),
    "kamera" to listOf("camera", "videocam"),
    "klodka" to listOf("lock"),
    "ksiezyc" to listOf("moon", "night", "dark mode"),
    "latarka" to listOf("flashlight", "torch"),
    "list" to listOf("mail", "email", "envelope"),
    "lista" to listOf("list", "checklist"),
    "lokalizacja" to listOf("location", "place", "pin"),
    "mapa" to listOf("map"),
    "minutnik" to listOf("timer"),
    "muzyka" to listOf("music", "audiotrack"),
    "notatka" to listOf("note", "description"),
    "obraz" to listOf("image", "photo", "picture"),
    "odswiez" to listOf("refresh", "sync"),
    "ogien" to listOf("fire", "flame"),
    "osoba" to listOf("person", "people"),
    "pogoda" to listOf("cloud", "weather", "sun", "thermostat"),
    "pociag" to listOf("train", "railway"),
    "powiadomienie" to listOf("notification", "notifications", "bell"),
    "pralka" to listOf("laundry", "washer"),
    "pranie" to listOf("laundry", "washer"),
    "rower" to listOf("bike", "bicycle"),
    "samochod" to listOf("car", "directions car"),
    "samolot" to listOf("flight", "airplane"),
    "serce" to listOf("favorite", "heart"),
    "siec" to listOf("wifi", "network"),
    "slonce" to listOf("sun", "sunny", "light mode"),
    "sluchawki" to listOf("headphones", "headset", "earbuds"),
    "strzalka" to listOf("arrow", "chevron"),
    "swiatlo" to listOf("light", "lightbulb"),
    "telefon" to listOf("phone", "smartphone", "mobile"),
    "temperatura" to listOf("thermostat", "temperature"),
    "ustawienia" to listOf("settings", "tune"),
    "wiadomosc" to listOf("message", "chat", "mail"),
    "wykres" to listOf("chart", "graph", "analytics"),
    "zarowka" to listOf("lightbulb", "light"),
    "zdjecie" to listOf("photo", "image", "camera"),
    "zegar" to listOf("clock", "schedule", "time"),
    "znacznik" to listOf("pin", "marker", "bookmark"),
)

internal fun parseMaterialCatalog(lines: Sequence<String>): List<MaterialGlyph> {
    val namesByGlyph = linkedMapOf<Int, MutableList<String>>()
    lines.forEach { line ->
        val name = line.substringBefore(' ')
        val code = line.substringAfter(' ', "").toIntOrNull(16)
        if (name.isNotBlank() && code != null && Character.isValidCodePoint(code)) {
            namesByGlyph.getOrPut(code) { mutableListOf() }.add(name)
        }
    }
    return namesByGlyph.map { (code, names) -> MaterialGlyph(code, names) }
}

internal fun loadMaterialCatalog(context: Context): List<MaterialGlyph> =
    context.assets.open("icons/material-rounded.codepoints").bufferedReader().useLines(::parseMaterialCatalog)

internal fun findMaterialGlyphs(catalog: List<MaterialGlyph>, query: String): List<MaterialGlyph> {
    val normalized = normalizedIconSearch(query)
    if (normalized.isEmpty()) return catalog
    val terms = normalized.split(' ').map { listOf(it) + polishIconTerms[it].orEmpty() }
    return catalog.filter { glyph ->
        terms.all { alternatives -> alternatives.any { it in glyph.searchText } }
    }.sortedBy { !normalizedIconSearch(it.label).startsWith(normalized) }
}
