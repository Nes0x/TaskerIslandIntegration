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

class BuilderRow(val label: String = "", val value: String = "") {
    fun copy(label: String = this.label, value: String = this.value) = BuilderRow(label, value)
}

class BuilderState {
    var mode by mutableStateOf("item")
    var step by mutableIntStateOf(0)
    val values = mutableStateMapOf<String, String>()
    val buttons = mutableStateListOf<SurfaceButton>()
    val rows = mutableStateListOf<BuilderRow>()

    fun setField(fieldName: String, fieldValue: String) { if (fieldValue.isEmpty()) values.remove(fieldName) else values[fieldName] = fieldValue }

    var dialog by mutableStateOf("")
    var rejectedSource by mutableStateOf<String?>(null)
        private set
    var editingJson by mutableStateOf<String?>(null)
    var pendingFile by mutableStateOf("")
    var graphicalJson by mutableStateOf(false)
    var projectIdentifier by mutableStateOf<String?>(null)
    var portable by mutableStateOf(false)
    private var original by mutableStateOf(JSONObject())
    var unsupported by mutableStateOf<List<String>>(emptyList())
        private set

    internal fun restoreValues(jsonObject: JSONObject, unknown: List<String>, rejected: String?) {
        rejectedSource = rejected
        original = jsonObject
        values.putAll(parseConfiguration(jsonObject))
        unsupported = unknown
    }

    internal fun acknowledgeUnknown() { unsupported = emptyList() }

    internal fun openExisting(mode: String, previous: IslandConfiguration) {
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
        projectIdentifier = null
        portable = false
        original = JSONObject()
        unsupported = emptyList()
    }

    internal fun draft(): IslandConfiguration = buildMap {
        putAll(this@BuilderState.values)
        if (buttons.isNotEmpty()) put("exp_buttons", SurfaceButton.encode(buttons))
        if (rows.isNotEmpty()) {
            val array = JSONArray()
            rows.forEach { array.put(JSONObject().put("label", it.label).put("value", it.value)) }
            put("exp_rows", array.toString())
        }
    }

    internal fun rules() = BuilderRules(mode, draft())
    fun buildConfiguration(): IslandConfiguration = rules().payload()
    internal fun errors(rules: BuilderRules = rules()): List<String> = buildList {
        addAll(rules.errors())
        if (rules.surface && buttons.any { it.label.isBlank() }) add(localizedText("Uzupełnij etykiety przycisków", "Enter button labels"))
        if (rules.surface && rows.any { it.label.isBlank() }) add(localizedText("Uzupełnij etykiety wierszy", "Enter row labels"))
    }
    internal fun json(configuration: IslandConfiguration = buildConfiguration()) = BuilderJson.encode(configuration, original)

    internal fun importJson(text: String, locked: String? = null, command: String? = null, acceptUnknown: Boolean = false) {
        val jsonObject = BuilderJson.parse(text)
        val importedValues = parseConfiguration(jsonObject).toMutableMap()
        val newMode = BuilderJson.mode(importedValues)
        if (newMode == "action" && !importedValues.stringValue("action").dynamic()) importedValues["action"] = importedValues.stringValue("action").trim().lowercase()
        require((locked == null || locked == newMode) && (command == null || command == importedValues["action"])) {
            localizedText("JSON nie pasuje do tego bloku Taskera.", "JSON does not match this Tasker block.")
        }
        if (newMode != "action") importedValues.remove("kind")
        if (newMode == "brief" && "tap" in importedValues) {
            importedValues["brief_tap"] = importedValues.briefTap()
            importedValues.remove("tap")
        }
        val rules = BuilderRules(newMode, importedValues)
        val unknown = (importedValues.keys - rules.fields.keys).toMutableList()
        BuilderJson.cleanLists(importedValues, unknown, "")
        require(acceptUnknown || unknown.isEmpty()) {
            localizedText("Nieobsługiwane pola", "Unsupported fields") + " · " + unknown.joinToString()
        }
        val parsedButtons = SurfaceButton.parse(importedValues.stringValue("exp_buttons"))
        val parsedRows = pairs(importedValues.stringValue("exp_rows"), "label", "value")
        reset(newMode)
        jsonObject.remove("token")
        portable = importedValues.keys.any { it in extendedFields }
        original = jsonObject
        unsupported = unknown
        values.putAll(importedValues.filterKeys { it in rules.fields })
        if (parsedButtons.isNotEmpty() && !importedValues.stringValue("exp_buttons").matches(Regex("%[A-Za-z0-9_]+%?"))) {
            values.remove("exp_buttons")
            buttons.addAll(parsedButtons)
        }
        if (parsedRows.isNotEmpty() && !importedValues.stringValue("exp_rows").matches(Regex("%[A-Za-z0-9_]+%?"))) {
            values.remove("exp_rows")
            rows.addAll(parsedRows.map { BuilderRow(it.first, it.second) })
        }
    }

    fun load(text: String): String = try {
        importJson(text, acceptUnknown = true)
        if (unsupported.isEmpty()) localizedText("Wczytano.", "Loaded.") else
            localizedText("Pominięto pola", "Skipped fields") + " · " + unsupported.joinToString()
    } catch (exception: Exception) {
        localizedText("Błędny JSON: ${exception.message}", "Invalid JSON: ${exception.message}")
    }

}

internal fun BuilderState.events(allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    if (mode == "action") return emptyList()
    if (mode == "option") return buildList {
        add(localizedText("option · %id = klucz opcji, %value = true/false", "option · %id = option key, %value = true/false"))
        if ("callback" in Gestures.tokens(rules.payload().stringValue("on_expire"), allowOpen)) add("expire")
    }
    val payload = rules.payload()
    val expandable = payload.hasExpanded()
    fun callback(actions: String) = "callback" in Gestures.tokens(actions, allowOpen)
    fun fires(field: String, default: String = "") = callback(payload[field] ?: default)
    val callbackEvents = mutableListOf<String>()
    if (mode == "item") {
        if (fires("tap", if (expandable) "default" else "callback")) callbackEvents += "tap"
        if (fires("long_press", "callback")) callbackEvents += localizedText("long (nie dojdzie, jeśli w Essentials przypisano akcję long press)", "long (unavailable if Essentials overrides long press)")
        if (fires("on_open", "callback")) callbackEvents += "open"
    }
    if (mode == "brief" && payload.hasBriefPage() && callback(payload.briefTap())) callbackEvents += localizedText("tap · po otwarciu strony karty", "tap · when the card page opens")
    val hasSurface = when (mode) {
        "brief" -> payload.hasBriefPage()
        "item" -> expandable
        else -> true
    }
    if (hasSurface) {
        if (fires("expanded_tap", "callback")) callbackEvents += "expanded_tap"
        if (payload.containsKey("exp_input") && fires("input_action", "callback")) callbackEvents += localizedText("input: %value = wpisany tekst", "input: %value = entered text")
        buttons.filter { it.label.isNotBlank() && callback(it.actions) }.forEach {
            callbackEvents += "button · ${it.label} · %id = ${it.identifier.ifBlank { "(puste)" }}" +
                if (it.value.isNotBlank()) " · %value = ${it.value}" else ""
        }
        if (payload.expandedPages().orEmpty().size > 1 && fires("on_page")) callbackEvents += localizedText("page · %value = numer strony", "page · %value = page number")
        if (fires("on_shown")) callbackEvents += "shown"
        if (fires("on_hidden")) callbackEvents += "hidden"
    }
    val expandedTimeout = payload.integerOrNull("expanded_timeout_s")
    if (expandable && (expandedTimeout == null || expandedTimeout > 0) && fires("on_timeout")) callbackEvents += "timeout"
    if (mode == "item" && payload.booleanValue("dismissible") && fires("on_dismiss")) callbackEvents += "dismiss"
    if (fires("on_expire")) callbackEvents += "expire"
    return callbackEvents
}

internal fun BuilderState.warnings(allowOpen: Boolean, rules: BuilderRules = rules()): List<String> {
    val payload = rules.payload()
    val warnings = mutableListOf<String>()
    val inactive = rules.inputKeys - payload.keys
    if (inactive.isNotEmpty()) warnings += localizedText("Nieaktywne", "Inactive") + " · " + inactive.joinToString()
    val dynamic = payload.filterValues { it.dynamic() }.keys
    if (dynamic.isNotEmpty()) warnings += localizedText("Zależne od zmiennych Taskera", "Conditional on Tasker variables") + " · " + dynamic.joinToString()
    if ("priority" in payload || "priority_override" in payload) warnings += localizedText("Kolejność (11–100)", "Order (11–100)") + " · priority_override → Essentials → priority"
    if (mode == "brief" && payload.hasBriefPage() && Gestures.tokens(payload.briefTap(), true).any { it in setOf("remove","clear","dismiss","collapse") })
        warnings += localizedText("Akcja zamknie stronę zaraz po otwarciu.", "This action closes the page as soon as it opens.")
    fun integerValue(fieldName: String) = payload[fieldName]?.trim()?.toIntOrNull()
    fun tooLong(fieldName: String, maximumLength: Int) { if ((payload[fieldName] ?: "").length > maximumLength) warnings += localizedText("$fieldName: max $maximumLength znaków, host przytnie resztę.", "$fieldName: maximum $maximumLength characters. The host truncates longer text.") }

    fun checkActions(key: String, value: String) {
        val tokens = Gestures.tokens(value, true)
        val ignored = tokens.filter { it !in rules.actions(key) && !it.startsWith("expand:") && !it.dynamic() }
        if (ignored.isNotEmpty()) warnings += "$key · " + localizedText("Bez efektu", "No effect") + " · " + ignored.joinToString()
        if (tokens.size > 1 && tokens.any { it == "ignore" || it == "default" }) {
            warnings += "$key · " + localizedText("Sprawdź kolejność akcji", "Review action order") + " · " + tokens.joinToString(" → ")
        }
    }
    rules.fields.values.filter { it.type == BuilderFieldType.GESTURE && it.key in payload }.forEach { checkActions(it.key, payload.stringValue(it.key)) }
    if ("exp_buttons" in payload) buttons.forEach { checkActions("button", it.actions) }
    if (mode == "action") {
        if (payload["action"].isNullOrBlank()) warnings += localizedText("Wybierz akcję.", "Choose an action.")
        else if (payload["action"] == "batch") {
            if (!payload.stringValue("entries").dynamic() && runCatching { IslandEntries.batch(payload, 0) { emptyList() } }.isFailure)
                warnings += localizedText("entries musi zawierać od 1 do 23 prawidłowych konfiguracji wpisów.", "entries must contain 1 to 23 valid configurations.")
        } else if ((payload["action"] ?: "") != "clear" && (payload["action"] ?: "") != "republish" && payload["key"].isNullOrBlank())
            warnings += localizedText("Bez key akcja dotyczy elementu „default”.", "Without key the action targets default.")
        return warnings
    }
    if (payload["key"].isNullOrBlank()) warnings += localizedText("Brak key: użyty zostanie „default”, a każdy kolejny element nadpisze poprzedni.", "Missing key. Each new item will overwrite default.")
    runCatching { IslandEntries.validateKey(mode, IslandEntries.targetKey(payload)) }
        .onFailure { warnings += it.message.orEmpty() }
    if ((payload["key"] ?: "").length > 40) warnings += localizedText("key: max 40 znaków, reszta zostanie obcięta.", "key is limited to 40 characters. Longer keys are truncated.")

    tooLong("text", 32); tooLong("text2", 32); tooLong("line_start", 120); tooLong("line_end", 120)
    tooLong("subtitle", 120); tooLong("trailing_text", 16)
    if (mode == "brief") tooLong("title", 32)
    if (mode == "option") tooLong("title", 48)

    integerValue("exp_progress")?.let { if (it !in 0..100) warnings += localizedText("exp_progress: poza 0 do 100 zostanie przycięte.", "exp_progress will be limited to 0–100.") }
    integerValue("expanded_timeout_s")?.let { if (it !in 0..86400) warnings += localizedText("expanded_timeout_s: dozwolone 0 do 86400 sekund.", "expanded_timeout_s must be between 0 and 86400 seconds.") }
    if (integerValue("expanded_timeout_s")?.let { it > 0 } == true && !payload.hasExpanded())
        warnings += localizedText("expanded_timeout_s wymaga widoku rozwiniętego.", "expanded_timeout_s requires an expanded view.")
    if (integerValue("expanded_timeout_s") == 0 && payload.stringValue("on_timeout").isNotBlank())
        warnings += localizedText("on_timeout nie wykona się, gdy expanded_timeout_s wynosi 0.", "on_timeout will not run when expanded_timeout_s is 0.")
    integerValue("exp_height")?.let {
        val range = if (mode == "attach") 40..240 else 80..640
        if (it !in range) warnings += localizedText("exp_height: dozwolone ${range.first} do ${range.last} dp, inne wartości zostaną przycięte.", "exp_height must be ${range.first}–${range.last} dp. Other values will be clamped.")
    }
    integerValue("page_height")?.let { if (it !in 80..640) warnings += localizedText("page_height zostanie ograniczone do 80–640 dp.", "page_height will be limited to 80–640 dp.") }
    if (mode == "item" && payload.stringValue("compact_cells").isNotBlank() && payload.compactCellConfigurations() == null)
        warnings += localizedText("compact_cells wymaga listy JSON z jedną lub dwiema komórkami i unikalnymi kluczami. Użyty zostanie zwykły układ.", "compact_cells requires a JSON list of one or two cells with unique keys. Using the standard layout.")
    if (mode == "item" && payload.compactCellConfigurations() == null && payload.stringValue("icon_b64").ifBlank { payload.stringValue("emoji") }.isNotBlank() && payload.stringValue("text").isNotBlank() && payload.stringValue("text2").isNotBlank())
        warnings += localizedText("W pigułce mieszczą się dwie komórki. Ikona i text mają pierwszeństwo przed text2.", "A pill fits two cells. The icon and text take priority over text2.")
    if (mode == "brief" && payload.hasBriefPage() && payload.briefTap().contains("collapse", true) && buttons.isNotEmpty())
        warnings += localizedText("Karta zwija się zaraz po kliknięciu. Aby używać przycisków, ustaw dla brief_tap samo callback lub default.", "The card collapses on tap. For buttons use callback alone or default for brief_tap.")
    if (payload["priority_override"] != null) warnings += localizedText("Priorytet: mniejsza liczba = ważniejszy element.", "Priority: lower numbers have higher priority.")
    if (payload["peek"]?.lowercase() in listOf("true", "1") && payload["expand"]?.lowercase() in listOf("true", "1"))
        warnings += localizedText("peek i expand naraz: peek zostanie pominięty.", "With both peek and expand, peek is ignored.")
    if (mode == "item" && payload["expand"]?.lowercase() in listOf("true", "1") && !payload.hasExpanded())
        warnings += localizedText("expand wymaga widoku rozwiniętego (dodaj np. exp_title).", "expand requires an expanded view (e.g. add exp_title).")
    if (payload["merge"]?.lowercase() in listOf("true", "1")) warnings += localizedText("merge: zmieni tylko podane pola istniejącego elementu o tym key.", "merge updates only supplied fields for this key.")
    if (buttons.any { it.label.isNotBlank() && it.actions.isBlank() }) warnings += localizedText("Przycisk bez akcji nie wykona polecenia. Wybierz callback, aby wysłać zdarzenie.", "A button without actions does nothing. Select callback to send an event.")
    listOf("accent", "exp_bg", "exp_text_color").forEach { key ->
        payload[key]?.let { value ->
            if (!value.dynamic() && parseColorValue(value) == null && !(key == "exp_bg" && value.equals("host", true))) {
                warnings += localizedText("$key: zły kolor „$value”.", "$key: invalid color “$value”.")
            }
        }
    }
    if (payload.stringValue("exp_pages").isNotBlank() && payload.expandedPages() == null)
        warnings += localizedText("exp_pages wymaga listy JSON zawierającej od 1 do 8 stron z polami treści.", "exp_pages requires a JSON list of 1 to 8 pages with content fields.")
    listOf("icon_b64", "line_icon_b64", "trailing_icon_b64", "exp_image_b64").forEach { fieldName ->
        if ((payload[fieldName] ?: "").length > 300_000) warnings += localizedText("$fieldName: bardzo duży Base64. Broadcast ma limit ok. 1 MB, zmniejsz obraz.", "$fieldName: large Base64 data. Reduce the image to fit the broadcast limit of about 1 MB.")
    }
    if (payload["dismissible"]?.lowercase() in listOf("true", "1") && "remove" !in Gestures.tokens(payload.stringValue("on_dismiss"), allowOpen)) {
        warnings += localizedText("dismissible: element pozostanie zapisany po zamknięciu gestem, chyba że dodasz remove do on_dismiss.", "dismissible: swiping keeps the saved item unless on_dismiss includes remove.")
    }
    if (mode == "attach") warnings += localizedText("Host pokazuje jeden dodatek, nowy zastępuje poprzedni.", "The host shows one attachment. A new one replaces it.")
    if (mode == "brief" && payload["page"]?.lowercase() == "false") warnings += localizedText("page:false: tap w kartę nic nie robi i Tasker się o nim nie dowie.", "page:false disables card taps and tap events in Tasker.")
    val actionFields = GROUPS.flatMap { it.fields }.filter { it.type == BuilderFieldType.GESTURE }.map { payload.stringValue(it.key) }
    if (!allowOpen && (actionFields + buttons.map { it.actions }).any { "open_app" in Gestures.tokens(it, true) })
        warnings += localizedText("open_app zamieni się w callback, dopóki bezpiecznik w zakładce Ustawienia jest wyłączony.", "open_app falls back to callback until enabled in Settings.")
    return warnings
}
