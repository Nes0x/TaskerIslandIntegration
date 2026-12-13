package pl.nes0x.taskerislandintergration

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import org.json.JSONArray
import org.json.JSONObject

internal class BuilderViewModel : ViewModel() {
    var recovery: java.io.File? = null
    override fun onCleared() { recovery?.delete() }
    var initialized = false
    val state = BuilderState()
}

class Kv(val label: String = "", val value: String = "") {
    fun copy(label: String = this.label, value: String = this.value) = Kv(label, value)
}

class BuilderState {
    var mode by mutableStateOf("item")
    var step by mutableIntStateOf(0)
    val values = mutableStateMapOf<String, String>()
    val buttons = mutableStateListOf<SurfaceButton>()
    val rows = mutableStateListOf<Kv>()

    fun set(k: String, v: String) { if (v.isEmpty()) values.remove(k) else values[k] = v }

    var dialog by mutableStateOf("")
    var rejectedSource by mutableStateOf<String?>(null)
        private set
    var editingJson by mutableStateOf<String?>(null)
    var pendingFile by mutableStateOf("")
    var graphicalJson by mutableStateOf(false)
    var projectId by mutableStateOf<String?>(null)
    var portable by mutableStateOf(false)
    private var original by mutableStateOf(JSONObject())
    var unsupported by mutableStateOf<List<String>>(emptyList())
        private set

    internal fun restoreValues(obj: JSONObject, unknown: List<String>, rejected: String?) {
        rejectedSource = rejected
        original = obj
        values.putAll(jsonToSpec(obj))
        unsupported = unknown
    }

    internal fun acknowledgeUnknown() { unsupported = emptyList() }

    internal fun openExisting(mode: String, previous: Spec) {
        reset(mode)
        val source = JSONObject((previous - "action" - "token") + ("kind" to mode)).toString()
        runCatching { importJson(source, locked = mode) }.onFailure {
            // Keep the host's data editable even when a legacy list exceeds today's limits.
            rejectedSource = source
            editingJson = source
            dialog = "import"
            unsupported = listOf(it.message.orEmpty())
        }
        previous["token"]?.let { values["token"] = it }
    }

    fun reset(newMode: String) {
        mode = newMode
        values.clear()
        buttons.clear()
        rows.clear()
        rejectedSource = null
        projectId = null
        portable = false
        original = JSONObject()
        unsupported = emptyList()
    }

    internal fun draft(): Spec = buildMap {
        putAll(this@BuilderState.values)
        if (buttons.isNotEmpty()) put("exp_buttons", SurfaceButton.encode(buttons))
        if (rows.isNotEmpty()) {
            val array = JSONArray()
            rows.forEach { array.put(JSONObject().put("label", it.label).put("value", it.value)) }
            put("exp_rows", array.toString())
        }
    }

    internal fun rules() = BuilderRules(mode, draft())
    fun spec(): Spec = rules().payload()
    internal fun errors(rules: BuilderRules = rules()): List<String> = buildList {
        addAll(rules.errors())
        if (rules.surface && buttons.any { it.label.isBlank() }) add(tr("Uzupełnij etykiety przycisków", "Enter button labels"))
        if (rules.surface && rows.any { it.label.isBlank() }) add(tr("Uzupełnij etykiety wierszy", "Enter row labels"))
    }
    internal fun json(spec: Spec = spec()) = BuilderJson.encode(spec, original)

    internal fun importJson(text: String, locked: String? = null, command: String? = null, acceptUnknown: Boolean = false) {
        val obj = BuilderJson.parse(text)
        val s = jsonToSpec(obj).toMutableMap()
        val newMode = BuilderJson.mode(s)
        if (newMode == "action" && !s.s("action").dynamic()) s["action"] = s.s("action").trim().lowercase()
        require((locked == null || locked == newMode) && (command == null || command == s["action"])) {
            tr("JSON nie pasuje do tego bloku Taskera.", "JSON does not match this Tasker block.")
        }
        if (newMode != "action") s.remove("kind")
        if (newMode == "brief" && "tap" in s) {
            s["brief_tap"] = s.briefTap()
            s.remove("tap")
        }
        val rules = BuilderRules(newMode, s)
        val unknown = (s.keys - rules.fields.keys).toMutableList()
        BuilderJson.cleanLists(s, unknown, "")
        require(acceptUnknown || unknown.isEmpty()) {
            tr("Nieobsługiwane pola", "Unsupported fields") + " · " + unknown.joinToString()
        }
        val parsedButtons = SurfaceButton.parse(s.s("exp_buttons"))
        val parsedRows = pairs(s.s("exp_rows"), "label", "value")
        reset(newMode)
        obj.remove("token")
        portable = s.keys.any { it in extendedFields }
        original = obj
        unsupported = unknown
        values.putAll(s.filterKeys { it in rules.fields })
        if (parsedButtons.isNotEmpty() && !s.s("exp_buttons").matches(Regex("%[A-Za-z0-9_]+%?"))) {
            values.remove("exp_buttons")
            buttons.addAll(parsedButtons)
        }
        if (parsedRows.isNotEmpty() && !s.s("exp_rows").matches(Regex("%[A-Za-z0-9_]+%?"))) {
            values.remove("exp_rows")
            rows.addAll(parsedRows.map { Kv(it.first, it.second) })
        }
    }

    fun load(text: String): String = try {
        importJson(text, acceptUnknown = true)
        if (unsupported.isEmpty()) tr("Wczytano.", "Loaded.") else
            tr("Pominięto pola", "Skipped fields") + " · " + unsupported.joinToString()
    } catch (e: Exception) {
        tr("Błędny JSON: ${e.message}", "Invalid JSON: ${e.message}")
    }

}

internal fun BuilderState.events(allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    if (mode == "action") return emptyList()
    if (mode == "option") return buildList {
        add(tr("option · %id = klucz opcji, %value = true/false", "option · %id = option key, %value = true/false"))
        if ("callback" in Gestures.tokens(rules.payload().s("on_expire"), allowOpen)) add("expire")
    }
    val m = rules.payload()
    val expandable = m.hasExpanded()
    fun callback(actions: String) = "callback" in Gestures.tokens(actions, allowOpen)
    fun fires(field: String, default: String = "") = callback(m[field] ?: default)
    val out = mutableListOf<String>()
    if (mode == "item") {
        if (fires("tap", if (expandable) "default" else "callback")) out += "tap"
        if (fires("long_press", "callback")) out += tr("long (nie dojdzie, jeśli w Essentials przypisano akcję long press)", "long (unavailable if Essentials overrides long press)")
        if (fires("on_open", "callback")) out += "open"
    }
    if (mode == "brief" && m.hasBriefPage() && callback(m.briefTap())) out += tr("tap · po otwarciu strony karty", "tap · when the card page opens")
    val hasSurface = when (mode) {
        "brief" -> m.hasBriefPage()
        "item" -> expandable
        else -> true
    }
    if (hasSurface) {
        if (fires("expanded_tap", "callback")) out += "expanded_tap"
        if (m.containsKey("exp_input") && fires("input_action", "callback")) out += tr("input: %value = wpisany tekst", "input: %value = entered text")
        buttons.filter { it.label.isNotBlank() && callback(it.actions) }.forEach {
            out += "button · ${it.label} · %id = ${it.id.ifBlank { "(puste)" }}" +
                if (it.value.isNotBlank()) " · %value = ${it.value}" else ""
        }
        if (m.expandedPages().orEmpty().size > 1 && fires("on_page")) out += tr("page · %value = numer strony", "page · %value = page number")
        if (fires("on_shown")) out += "shown"
        if (fires("on_hidden")) out += "hidden"
    }
    val expandedTimeout = m.i("expanded_timeout_s")
    if (expandable && (expandedTimeout == null || expandedTimeout > 0) && fires("on_timeout")) out += "timeout"
    if (mode == "item" && m.b("dismissible") && fires("on_dismiss")) out += "dismiss"
    if (fires("on_expire")) out += "expire"
    return out
}

internal fun BuilderState.warnings(allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    val m = rules.payload()
    val w = mutableListOf<String>()
    val inactive = rules.inputKeys - m.keys
    if (inactive.isNotEmpty()) w += tr("Nieaktywne", "Inactive") + " · " + inactive.joinToString()
    val dynamic = m.filterValues { it.dynamic() }.keys
    if (dynamic.isNotEmpty()) w += tr("Zależne od zmiennych Taskera", "Conditional on Tasker variables") + " · " + dynamic.joinToString()
    if ("priority" in m || "priority_override" in m) w += tr("Kolejność (11–100)", "Order (11–100)") + " · priority_override → Essentials → priority"
    if (mode == "brief" && m.hasBriefPage() && Gestures.tokens(m.briefTap(), true).any { it in setOf("remove","clear","dismiss","collapse") })
        w += tr("Akcja zamknie stronę zaraz po otwarciu.", "This action closes the page as soon as it opens.")
    fun num(k: String) = m[k]?.trim()?.toIntOrNull()
    fun tooLong(k: String, max: Int) { if ((m[k] ?: "").length > max) w += tr("$k: max $max znaków, host przytnie resztę.", "$k: maximum $max characters. The host truncates longer text.") }

    fun checkActions(key: String, value: String) {
        val tokens = Gestures.tokens(value, true)
        val ignored = tokens.filter { it !in rules.actions(key) && !it.startsWith("expand:") && !it.dynamic() }
        if (ignored.isNotEmpty()) w += "$key · " + tr("Bez efektu", "No effect") + " · " + ignored.joinToString()
        if (tokens.size > 1 && tokens.any { it == "ignore" || it == "default" }) {
            w += "$key · " + tr("Sprawdź kolejność akcji", "Review action order") + " · " + tokens.joinToString(" → ")
        }
    }
    rules.fields.values.filter { it.type == BuilderFieldType.GESTURE && it.key in m }.forEach { checkActions(it.key, m.s(it.key)) }
    if ("exp_buttons" in m) buttons.forEach { checkActions("button", it.actions) }
    if (mode == "action") {
        if (m["action"].isNullOrBlank()) w += tr("Wybierz akcję.", "Choose an action.")
        else if (m["action"] == "batch") {
            if (!m.s("entries").dynamic() && runCatching { IslandEntries.batch(m, 0) { emptyList() } }.isFailure)
                w += tr("entries musi zawierać od 1 do 23 prawidłowych konfiguracji wpisów.", "entries must contain 1 to 23 valid configurations.")
        } else if ((m["action"] ?: "") != "clear" && (m["action"] ?: "") != "republish" && m["key"].isNullOrBlank())
            w += tr("Bez key akcja dotyczy elementu „default”.", "Without key the action targets default.")
        return w
    }
    if (m["key"].isNullOrBlank()) w += tr("Brak key: użyty zostanie „default”, a każdy kolejny element nadpisze poprzedni.", "Missing key. Each new item will overwrite default.")
    runCatching { IslandEntries.validateKey(mode, IslandEntries.targetKey(m)) }
        .onFailure { w += it.message.orEmpty() }
    if ((m["key"] ?: "").length > 40) w += tr("key: max 40 znaków, reszta zostanie obcięta.", "key is limited to 40 characters. Longer keys are truncated.")

    tooLong("text", 32); tooLong("text2", 32); tooLong("line_start", 120); tooLong("line_end", 120)
    tooLong("subtitle", 120); tooLong("trailing_text", 16)
    if (mode == "brief") tooLong("title", 32)
    if (mode == "option") tooLong("title", 48)

    num("exp_progress")?.let { if (it !in 0..100) w += tr("exp_progress: poza 0 do 100 zostanie przycięte.", "exp_progress will be limited to 0–100.") }
    num("expanded_timeout_s")?.let { if (it !in 0..86400) w += tr("expanded_timeout_s: dozwolone 0 do 86400 sekund.", "expanded_timeout_s must be between 0 and 86400 seconds.") }
    if (num("expanded_timeout_s")?.let { it > 0 } == true && !m.hasExpanded())
        w += tr("expanded_timeout_s wymaga widoku rozwiniętego.", "expanded_timeout_s requires an expanded view.")
    if (num("expanded_timeout_s") == 0 && m.s("on_timeout").isNotBlank())
        w += tr("on_timeout nie wykona się, gdy expanded_timeout_s wynosi 0.", "on_timeout will not run when expanded_timeout_s is 0.")
    num("exp_height")?.let {
        val range = if (mode == "attach") 40..240 else 80..640
        if (it !in range) w += tr("exp_height: dozwolone ${range.first} do ${range.last} dp, inne wartości zostaną przycięte.", "exp_height must be ${range.first}–${range.last} dp. Other values will be clamped.")
    }
    num("page_height")?.let { if (it !in 80..640) w += tr("page_height zostanie ograniczone do 80–640 dp.", "page_height will be limited to 80–640 dp.") }
    if (mode == "item" && m.s("compact_cells").isNotBlank() && m.compactCellSpecs() == null)
        w += tr("compact_cells wymaga listy JSON z jedną lub dwiema komórkami i unikalnymi kluczami. Użyty zostanie zwykły układ.", "compact_cells requires a JSON list of one or two cells with unique keys. Using the standard layout.")
    if (mode == "item" && m.compactCellSpecs() == null && m.s("icon_b64").ifBlank { m.s("emoji") }.isNotBlank() && m.s("text").isNotBlank() && m.s("text2").isNotBlank())
        w += tr("W pigułce mieszczą się dwie komórki. Ikona i text mają pierwszeństwo przed text2.", "A pill fits two cells. The icon and text take priority over text2.")
    if (mode == "brief" && m.hasBriefPage() && m.briefTap().contains("collapse", true) && buttons.isNotEmpty())
        w += tr("Karta zwija się zaraz po kliknięciu. Aby używać przycisków, ustaw dla brief_tap samo callback lub default.", "The card collapses on tap. For buttons use callback alone or default for brief_tap.")
    if (m["priority_override"] != null) w += tr("Priorytet: mniejsza liczba = ważniejszy element.", "Priority: lower numbers have higher priority.")
    if (m["peek"]?.lowercase() in listOf("true", "1") && m["expand"]?.lowercase() in listOf("true", "1"))
        w += tr("peek i expand naraz: peek zostanie pominięty.", "With both peek and expand, peek is ignored.")
    if (mode == "item" && m["expand"]?.lowercase() in listOf("true", "1") && !m.hasExpanded())
        w += tr("expand wymaga widoku rozwiniętego (dodaj np. exp_title).", "expand requires an expanded view (e.g. add exp_title).")
    if (m["merge"]?.lowercase() in listOf("true", "1")) w += tr("merge: zmieni tylko podane pola istniejącego elementu o tym key.", "merge updates only supplied fields for this key.")
    if (buttons.any { it.label.isNotBlank() && it.actions.isBlank() }) w += tr("Przycisk bez akcji nie wykona polecenia. Wybierz callback, aby wysłać zdarzenie.", "A button without actions does nothing. Select callback to send an event.")
    listOf("accent", "exp_bg", "exp_text_color").forEach { key ->
        m[key]?.let { value ->
            if (!value.dynamic() && colorInt(value) == null && !(key == "exp_bg" && value.equals("host", true))) {
                w += tr("$key: zły kolor „$value”.", "$key: invalid color “$value”.")
            }
        }
    }
    if (m.s("exp_pages").isNotBlank() && m.expandedPages() == null)
        w += tr("exp_pages wymaga listy JSON zawierającej od 1 do 8 stron z polami treści.", "exp_pages requires a JSON list of 1 to 8 pages with content fields.")
    listOf("icon_b64", "line_icon_b64", "trailing_icon_b64", "exp_image_b64").forEach { k ->
        if ((m[k] ?: "").length > 300_000) w += tr("$k: bardzo duży Base64. Broadcast ma limit ok. 1 MB, zmniejsz obraz.", "$k: large Base64 data. Reduce the image to fit the broadcast limit of about 1 MB.")
    }
    if (m["dismissible"]?.lowercase() in listOf("true", "1") && "remove" !in Gestures.tokens(m.s("on_dismiss"), allowOpen)) {
        w += tr("dismissible: element pozostanie zapisany po zamknięciu gestem, chyba że dodasz remove do on_dismiss.", "dismissible: swiping keeps the saved item unless on_dismiss includes remove.")
    }
    if (mode == "attach") w += tr("Host pokazuje jeden dodatek, nowy zastępuje poprzedni.", "The host shows one attachment. A new one replaces it.")
    if (mode == "brief" && m["page"]?.lowercase() == "false") w += tr("page:false: tap w kartę nic nie robi i Tasker się o nim nie dowie.", "page:false disables card taps and tap events in Tasker.")
    val actionFields = GROUPS.flatMap { it.fields }.filter { it.type == BuilderFieldType.GESTURE }.map { m.s(it.key) }
    if (!allowOpen && (actionFields + buttons.map { it.actions }).any { "open_app" in Gestures.tokens(it, true) })
        w += tr("open_app zamieni się w callback, dopóki bezpiecznik w zakładce Ustawienia jest wyłączony.", "open_app falls back to callback until enabled in Settings.")
    return w
}
