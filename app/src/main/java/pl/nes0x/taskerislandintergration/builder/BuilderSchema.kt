package pl.nes0x.taskerislandintergration

/**
 * Kreator JSON-a dla Taskera. Wszystko, co kreator wie o polach, jest w tablicy GROUPS poniżej
 * (to ten sam zestaw co w DOCS.md). Wynik to `json:{...}` w jednej linii, gotowy do wklejenia
 * w Tasker → System → Send Intent → Extra.
 */

internal enum class BuilderFieldType { TEXT, MULTI, INT, DECIMAL, COLOR, BOOL, CHOICE, GESTURE, BUTTONS, ROWS }

internal class BuilderField(
    val key: String,
    val label: String,
    val type: BuilderFieldType,
    val help: String = "",
    val options: List<String> = emptyList(),
)

internal class BuilderGroup(val title: String, val kinds: Set<String>, val startOpen: Boolean, val fields: List<BuilderField>)

internal val TONES = listOf("accent", "alert", "none")
internal val ACTION_HELP by localized { linkedMapOf(
    "callback" to localizedText("Wyślij zdarzenie do Taskera z nazwą gestu, rodzajem elementu, kluczem i danymi.", "Send the gesture name, item type, key and data to Tasker."),
    "collapse" to localizedText("Zwiń wyspę. Działa dla elementu i otwartej strony Brief.", "Collapse the island for an item or an open Brief page."),
    "ignore" to localizedText("Pomiń tę akcję. Jeśli jest jedyna, gest nie wykonuje własnych akcji providera.", "Skip this action. Used alone, this gesture runs no provider actions."),
    "default" to localizedText("Zachowanie Essentials. Pigułka z widokiem rozwinie się. Karta Brief otworzy stronę.", "Use Essentials defaults. Expand a pill with a view or open a Brief card."),
    "expand" to localizedText("Rozwiń ten element. Wpisz expand:klucz, aby rozwinąć inny element. Z pigułki pojedyncze expand:brief otwiera przegląd Brief.", "Expand this item. Use expand:key for a different item. From a pill, expand:brief alone opens the Brief overview."),
    "dismiss" to localizedText("Zamknij bieżący element lub stronę Brief. Wpis pozostaje zapisany.", "Close the current item or Brief page without deleting it."),
    "remove" to localizedText("Usuń bieżący element i zaktualizuj Essentials.", "Remove this item and update Essentials."),
    "peek" to localizedText("Pokaż linię bieżącego elementu. Limit Essentials to jedno żądanie na 10 s.", "Show the current line. Essentials allows one request every 10 seconds."),
    "keep_alive" to localizedText("Odłóż automatyczne zwinięcie widoku.", "Delay automatic collapse."),
    "clear" to localizedText("Usuń wszystkie zapisane elementy, karty, dodatki i opcje.", "Remove all saved items, cards, attachments and options."),
    "open_app" to localizedText("Otwórz Tasker Island Integration, jeśli zezwalasz na to w Ustawieniach. W przeciwnym razie wyślij zdarzenie.", "Open Tasker Island Integration if allowed in Settings. Otherwise send an event."),
) }
internal val MODES by localized { listOf(
    "item" to localizedText("Pigułka", "Pill"),
    "brief" to localizedText("Karta Brief", "Brief card"),
    "attach" to localizedText("Dodatek audio", "Audio attachment"),
    "option" to localizedText("Przełącznik", "Switch"),
    "action" to localizedText("Polecenie", "Command"),
) }

private val ITEM = setOf("item")
internal val VIEW = setOf("item", "brief", "attach")
private val NOT_ACTION = setOf("item", "brief", "attach", "option")

private fun gesture(key: String, label: String, help: String) = BuilderField(key, label, BuilderFieldType.GESTURE, help)

internal val GROUPS: List<BuilderGroup> by localized { listOf(
    BuilderGroup(localizedText("Akcja", "Action"), setOf("action"), true, listOf(
        BuilderField("action", localizedText("Akcja", "Action"), BuilderFieldType.CHOICE, localizedText("Wybierz polecenie wysyłane do Essentials albo zapisanych elementów.", "Choose a command for Essentials or saved items."),
            listOf("remove", "clear", "expand", "collapse", "dismiss", "peek", "keep_alive", "republish", "open_app", "batch")),
        BuilderField("kind", localizedText("Rodzaj celu", "Target type"), BuilderFieldType.CHOICE, localizedText("Puste pole wybiera item. Dla clear puste pole usuwa wszystkie rodzaje.", "Defaults to item. For clear, leave blank to remove all types."), listOf("item", "brief", "attach", "option")),
        BuilderField("key", "key", BuilderFieldType.TEXT, localizedText("Id elementu, na którym działa akcja.", "ID of the target item.")),
        BuilderField("entries", localizedText("Wpisy pakietu (JSON)", "Batch entries (JSON)"), BuilderFieldType.MULTI, localizedText("Lista od 1 do 23 konfiguracji dla akcji batch, publikowanych razem.", "Provide 1 to 23 configurations to publish together with batch.")),
        BuilderField("peek_ms", "peek_ms", BuilderFieldType.INT, localizedText("Od 1000 do 8000 ms. Wpisz 0, aby użyć ustawienia Essentials.", "1000–8000 ms. Enter 0 to use the Essentials setting.")),
        BuilderField("token", "token", BuilderFieldType.TEXT, localizedText("Wymagany dla intencji API, chyba że świadomie włączono tryb otwarty.", "Required for API intents unless open mode is explicitly enabled.")),
    )),
    BuilderGroup(localizedText("Ogólne", "General"), NOT_ACTION, true, listOf(
        BuilderField("key", "key", BuilderFieldType.TEXT, localizedText("Id elementu (max 40 znaków). Ten sam key = aktualizacja. Puste = „default”.", "Item ID (up to 40 characters). Reuse a key to update. Defaults to default.")),
        BuilderField("data", localizedText("Dane dla Taskera (data)", "Tasker data (data)"), BuilderFieldType.TEXT, localizedText("Dowolny tekst zwracany w każdym zdarzeniu jako %data.", "Any text returned in each event as %data.")),
    )),
    BuilderGroup(localizedText("Aktualizacja i wygaśnięcie", "Updates and expiry"), NOT_ACTION, false, listOf(
        BuilderField("expire_s", localizedText("Wygaśnięcie (s)", "Expiry (s)"), BuilderFieldType.INT, localizedText("Liczba sekund do usunięcia. Przy merge wpisz 0, aby anulować wygaśnięcie. Puste pole zachowuje poprzedni czas.", "Seconds until removal. For merge, enter 0 to cancel expiry or leave blank to keep the previous time.")),
        BuilderField("merge", localizedText("Zmień tylko podane pola", "Update supplied fields only"), BuilderFieldType.BOOL, localizedText("Tak = zmień tylko podane pola istniejącego elementu.", "Yes updates only the supplied fields of an existing item.")),
        BuilderField("token", "token", BuilderFieldType.TEXT, localizedText("Wymagany dla intencji API, chyba że świadomie włączono tryb otwarty.", "Required for API intents unless open mode is explicitly enabled.")),
    )),
    BuilderGroup(localizedText("Pigułka", "Pill"), ITEM, true, listOf(
        BuilderField("emoji", "emoji", BuilderFieldType.TEXT, localizedText("Ikona jako emoji. Brak ikony i tekstu = kropka.", "Emoji icon. Without an icon or text, a dot appears.")),
        BuilderField("icon_b64", "icon_b64", BuilderFieldType.MULTI, localizedText("Ikona PNG w Base64 (ma pierwszeństwo przed emoji).", "Base64 PNG icon. Overrides the emoji.")),
        BuilderField("text", "text", BuilderFieldType.TEXT, localizedText("Max 32 znaki. Razem z ikoną max 2 komórki.", "Up to 32 characters. Two cells including the icon.")),
        BuilderField("text2", "text2", BuilderFieldType.TEXT, localizedText("Druga komórka tekstu, max 32 znaki.", "Second text cell, up to 32 characters.")),
        BuilderField("tone", "tone", BuilderFieldType.CHOICE, localizedText("Domyślny odcień ikony linii i własnych komórek.", "Default tint for the line icon and custom cells."), TONES),
        BuilderField("text_tone", "text_tone", BuilderFieldType.CHOICE, localizedText("Odcień komórki text w SDK. Essentials nadaje tekstowi kolor swojego motywu.", "SDK tint for text. Essentials uses its theme color for text."), TONES),
        BuilderField("text2_tone", "text2_tone", BuilderFieldType.CHOICE, localizedText("Odcień komórki text2 w SDK. Essentials nadaje tekstowi kolor swojego motywu.", "SDK tint for text2. Essentials uses its theme color for text."), TONES),
        BuilderField("icon_tone", "icon_tone", BuilderFieldType.CHOICE, localizedText("Kolor ikony. none zostawia kolory bitmapy.", "Icon tint. Use none to keep bitmap colors."), TONES),
        BuilderField("solo_only", "solo_only", BuilderFieldType.BOOL, localizedText("Tekst widoczny tylko, gdy jest sam.", "Show text only when alone.")),
        BuilderField("text2_solo_only", "text2_solo_only", BuilderFieldType.BOOL, localizedText("To samo dla text2.", "Same rule for text2.")),
        BuilderField("icon_solo_only", "icon_solo_only", BuilderFieldType.BOOL, localizedText("To samo dla ikony.", "Same rule for the icon.")),
        BuilderField("compact_visible", localizedText("Pokaż pigułkę", "Show pill"), BuilderFieldType.BOOL, localizedText("Nie = bez pigułki (tylko peek i rozwinięcie).", "No hides the pill, keeping peek and expansion.")),
        BuilderField("placement", localizedText("Pozycja", "Placement"), BuilderFieldType.CHOICE, localizedText("pinned = przypięty obok kamery.", "Use pinned to pin next to the camera."), listOf("dynamic", "pinned")),
        BuilderField("priority", localizedText("Priorytet", "Priority"), BuilderFieldType.INT, localizedText("Domyślnie 30. Mniejsza liczba daje wyższy priorytet. Kolejność ustawiona w Essentials ma pierwszeństwo.", "Defaults to 30. Lower numbers have higher priority. The order in Essentials takes precedence.")),
        BuilderField("priority_override", localizedText("Wymuś priorytet", "Override priority"), BuilderFieldType.INT, localizedText("Tymczasowa pilność, wyprzedza kolejność z Essentials (np. 15).", "Temporary priority overrides the Essentials order (e.g. 15).")),
        BuilderField("dismissible", localizedText("Zamknięcie gestem", "Swipe to dismiss"), BuilderFieldType.BOOL, localizedText("Pozwala zamknąć rozwinięty element przeciągnięciem.", "Allow swiping to dismiss an expanded item.")),
    )),
    BuilderGroup(localizedText("Własny układ pigułki", "Custom pill layout"), ITEM, false, listOf(
        BuilderField("compact_cells", localizedText("Komórki pigułki (JSON)", "Pill cells (JSON)"), BuilderFieldType.MULTI,
            localizedText("Jedna lub dwie komórki. Każda obsługuje key, text, emoji, icon_b64, tone i solo_only. Ikona i tekst mogą być w jednej komórce. Poprawna lista zastępuje zwykły układ pigułki.", "One or two cells with key, text, emoji, icon_b64, tone and solo_only. A cell can combine an icon and text. A valid list replaces the standard layout.")),
    )),
    BuilderGroup(localizedText("Linia i po wysłaniu", "Line and actions after sending"), ITEM, false, listOf(
        BuilderField("line_visible", localizedText("Pokaż linię", "Show line"), BuilderFieldType.BOOL, localizedText("Domyślnie tak. Wyłączenie ukrywa treść linii.", "Enabled by default. Turn off to hide line content.")),
        BuilderField("line_tone", "line_tone", BuilderFieldType.CHOICE, localizedText("Odcień ikony na linii. Dziedziczy tone.", "Line icon tint. Inherits tone."), TONES),
        BuilderField("line_emoji", localizedText("Emoji linii", "Line emoji"), BuilderFieldType.TEXT, localizedText("Osobna ikona w linii. Domyślnie ikona pigułki.", "Separate line icon. Defaults to the pill icon.")),
        BuilderField("line_icon_b64", localizedText("Ikona linii w Base64", "Base64 line icon"), BuilderFieldType.MULTI, localizedText("Priorytet nad line_emoji. Puste pole zachowuje ikonę pigułki lub line_emoji.", "Overrides line_emoji. Leave blank to use the pill icon or line_emoji.")),
        BuilderField("line_start", localizedText("Początek linii", "Line start"), BuilderFieldType.TEXT, localizedText("Lewy tekst linii. Domyślnie pole text. Maks. 120 znaków.", "Left text, up to 120 characters. Defaults to text.")),
        BuilderField("line_end", localizedText("Koniec linii", "Line end"), BuilderFieldType.TEXT, localizedText("Tekst po prawej w linii, max 120 znaków.", "Right text, up to 120 characters.")),
        BuilderField("peek", localizedText("Pokaż linię po wysłaniu", "Peek after sending"), BuilderFieldType.BOOL, localizedText("Pokaż linię po wysłaniu (raz na 10 s).", "Show line after sending (once every 10 seconds).")),
        BuilderField("peek_ms", "peek_ms", BuilderFieldType.INT, localizedText("Czas linii od 1000 do 8000 ms. Wpisz 0, aby użyć ustawienia Essentials.", "Line duration from 1000 to 8000 ms. Use 0 for the Essentials setting.")),
        BuilderField("expand", localizedText("Rozwiń po wysłaniu", "Expand after sending"), BuilderFieldType.BOOL, localizedText("Rozwiń po wysłaniu (raz na 30 s, wymaga widoku rozwiniętego).", "Expand after sending (once every 30 seconds, requires an expanded view).")),
    )),
    BuilderGroup(localizedText("Karta Brief", "Brief card"), setOf("brief"), true, listOf(
        BuilderField("title", localizedText("Tytuł karty", "Card title"), BuilderFieldType.TEXT, localizedText("Maks. 32 znaki w wierszu karty.", "Up to 32 characters in the card row.")),
        BuilderField("subtitle", localizedText("Podtytuł", "Subtitle"), BuilderFieldType.TEXT, localizedText("Maks. 120 znaków w wierszu karty.", "Up to 120 characters in the card row.")),
    )),
    BuilderGroup(localizedText("Wygląd wiersza Brief", "Brief row appearance"), setOf("brief"), false, listOf(
        BuilderField("emoji", "emoji", BuilderFieldType.TEXT, localizedText("Ikona z lewej.", "Left icon.")),
        BuilderField("icon_b64", "icon_b64", BuilderFieldType.MULTI, localizedText("Ikona PNG w Base64.", "Base64 PNG icon.")),
        BuilderField("trailing_text", "trailing_text", BuilderFieldType.TEXT, localizedText("Tekst z prawej, max 16 znaków.", "Right text, up to 16 characters.")),
        BuilderField("trailing_emoji", "trailing_emoji", BuilderFieldType.TEXT, localizedText("Ikona z prawej.", "Right icon.")),
        BuilderField("trailing_icon_b64", "trailing_icon_b64", BuilderFieldType.MULTI, localizedText("Ikona z prawej jako Base64.", "Base64 right icon.")),
        BuilderField("tone", "tone", BuilderFieldType.CHOICE, localizedText("Odcień ikony po lewej. Tekst używa kolorów Essentials.", "Left icon tint. Text uses Essentials colors."), TONES),
        BuilderField("trailing_tone", "trailing_tone", BuilderFieldType.CHOICE, localizedText("Odcień ikony po prawej. Tekst używa kolorów Essentials.", "Right icon tint. Text uses Essentials colors."), TONES),
        BuilderField("text", localizedText("Zapasowy tytuł (text)", "Fallback title (text)"), BuilderFieldType.TEXT, localizedText("Używany, jeśli title jest pusty. Maks. 32 znaki.", "Used when title is blank. Up to 32 characters.")),
    )),
    BuilderGroup(localizedText("Kliknięcie i strona Brief", "Brief tap and page"), setOf("brief"), true, listOf(
        BuilderField("page", localizedText("Włącz stronę (page)", "Enable page (page)"), BuilderFieldType.BOOL, localizedText("Domyślnie tak. Strona pozwala obsłużyć kliknięcie karty i wyświetlić własną treść oraz przyciski.", "Enabled by default. A page handles card taps and displays custom content and buttons.")),
        gesture("brief_tap", localizedText("Po kliknięciu karty (brief_tap)", "On card tap (brief_tap)"), localizedText("Po uruchomieniu strony: callback wysyła %gesture=tap, callback+collapse zwija Brief, default pokazuje stronę.", "When the page opens, callback sends %gesture=tap, callback+collapse collapses Brief and default shows the page.")),
        BuilderField("page_header", localizedText("Użyj nagłówka karty", "Use card header"), BuilderFieldType.BOOL, localizedText("Domyślnie tak. Tytuł i podtytuł wypełniają puste exp_title i exp_body.", "Enabled by default. Title and subtitle fill empty exp_title and exp_body fields.")),
        BuilderField("page_height", localizedText("Wysokość startowa strony", "Initial page height"), BuilderFieldType.INT, localizedText("80–640 dp. Essentials dostosuje rozmiar po wczytaniu treści.", "80–640 dp. Essentials adjusts the size after loading the content.")),
    )),
    BuilderGroup(localizedText("Dodatek pod odtwarzaczem", "Attachment below player"), setOf("attach"), true, listOf(
        BuilderField("match_title", "match_title", BuilderFieldType.TEXT, localizedText("Tytuł utworu. Bez niego tylko gdy żadna apka nie pasuje.", "Track title. Without it, appears only if no app matches.")),
        BuilderField("beat_ms", localizedText("Rytm poświaty (ms)", "Glow period (ms)"), BuilderFieldType.DECIMAL, localizedText("Rytm poświaty 250 do 2000 ms.", "Glow interval from 250 to 2000 ms.")),
        BuilderField("beat_offset_ms", localizedText("Przesunięcie (ms)", "Offset (ms)"), BuilderFieldType.DECIMAL, localizedText("Przesunięcie rytmu.", "Beat offset.")),
        BuilderField("moving_lights", localizedText("Ruchome światła", "Moving lights"), BuilderFieldType.BOOL, localizedText("Nie = nieruchoma poświata.", "No keeps the glow still.")),
    )),
    BuilderGroup(localizedText("Opcja", "Option"), setOf("option"), true, listOf(
        BuilderField("title", "title", BuilderFieldType.TEXT, localizedText("Napis przy przełączniku, maks. 48 znaków.", "Switch label, up to 48 characters.")),
        BuilderField("text", localizedText("Zapasowy tytuł (text)", "Fallback title (text)"), BuilderFieldType.TEXT, localizedText("Używany przy pustym title. Domyślnie nazwa klucza.", "Used when title is blank. Defaults to the key.")),
        BuilderField("checked", localizedText("Stan początkowy", "Initial state"), BuilderFieldType.BOOL, localizedText("Ustaw, czy przełącznik ma być włączony po dodaniu.", "Choose whether the switch starts turned on.")),
    )),
    BuilderGroup(localizedText("Widok elementu", "Item view"), ITEM, false, listOf(
        BuilderField("expanded", localizedText("Widok rozwinięty", "Expanded view"), BuilderFieldType.BOOL, localizedText("Włącz widok rozwinięty także wtedy, gdy nie ma jeszcze pól exp_*.", "Enable expanded view even without exp_* fields.")),
    )),
    BuilderGroup(localizedText("Czas po rozwinięciu", "Expansion timer"), ITEM, false, listOf(
        BuilderField("expanded_timeout_s", localizedText("Czas w widoku rozwiniętym (s)", "Expanded duration (s)"), BuilderFieldType.INT,
            localizedText("Odliczanie zaczyna się po rozwinięciu. Puste pole używa ustawienia Essentials, a 0 wyłącza timer.", "Starts on expansion. Leave blank for the Essentials setting or enter 0 to disable the timer.")),
        gesture("on_timeout", localizedText("Po upływie czasu", "On timeout"), localizedText("Puste pole czasu używa ustawienia Essentials. Domyślnie widok się zwija; możesz wybrać callback, usunięcie elementu lub połączyć akcje.", "Leave the duration blank for the Essentials setting. The view collapses by default. You can send a callback, remove the item or combine actions.")),
    )),
    BuilderGroup(localizedText("Treść widoku", "View content"), VIEW, false, listOf(
        BuilderField("exp_emoji", "exp_emoji", BuilderFieldType.TEXT, localizedText("Duże emoji na górze.", "Large emoji at the top.")),
        BuilderField("exp_title", "exp_title", BuilderFieldType.TEXT, localizedText("Tytuł (pogrubiony).", "Bold title.")),
        BuilderField("exp_body", "exp_body", BuilderFieldType.MULTI, localizedText("Treść.", "Body text.")),
        BuilderField("exp_image_b64", "exp_image_b64", BuilderFieldType.MULTI, localizedText("Obraz w Base64, wysokość do 180 dp.", "Base64 image up to 180 dp high.")),
        BuilderField("exp_progress", localizedText("Postęp (%)", "Progress (%)"), BuilderFieldType.INT, localizedText("Pasek postępu 0 do 100.", "Progress from 0 to 100.")),
        BuilderField("exp_progress_label", localizedText("Podpis postępu", "Progress label"), BuilderFieldType.TEXT, localizedText("Podpis nad paskiem (tylko razem z exp_progress).", "Label above the bar (requires exp_progress).")),
        BuilderField("exp_rows", "exp_rows", BuilderFieldType.ROWS, localizedText("Wiersze etykieta/wartość.", "Label and value rows.")),
        BuilderField("exp_pages", localizedText("Strony treści (JSON)", "Content pages (JSON)"), BuilderFieldType.MULTI, localizedText("Do 8 stron przełączanych przyciskami. Każda może nadpisać tytuł, treść, obraz, postęp, emoji i wiersze.", "Up to 8 pages with navigation buttons. Each can override title, text, image, progress, emoji and rows.")),
        gesture("on_page", localizedText("Po zmianie strony", "On page change"), localizedText("Callback wysyła %gesture=page i numer strony w %value.", "Callback sends %gesture=page and the page number in %value.")),
        BuilderField("exp_input", localizedText("Podpowiedź pola tekstowego", "Text input hint"), BuilderFieldType.TEXT, localizedText("Pole tekstowe, wartość to podpowiedź. Wysyła zdarzenie input z %value.", "Text input with the specified hint. Sends an input event with %value.")),
        BuilderField("exp_input_button", "exp_input_button", BuilderFieldType.TEXT, localizedText("Napis na przycisku pola (domyślnie OK).", "Input button label (defaults to OK).")),
        BuilderField("input_clear", localizedText("Wyczyść po wysłaniu", "Clear after sending"), BuilderFieldType.BOOL, localizedText("Domyślnie tak. Wybierz nie, aby zachować wpis dla następnego kliknięcia.", "Enabled by default. Choose no to keep the text for the next tap.")),
    )),
    BuilderGroup(localizedText("Przyciski", "Buttons"), VIEW, false, listOf(
        BuilderField("exp_buttons", "exp_buttons", BuilderFieldType.BUTTONS),
        BuilderField("exp_button_columns", localizedText("Przyciski w wierszu", "Buttons per row"), BuilderFieldType.CHOICE, localizedText("Domyślnie 2 na stronie Brief i 4 w pozostałych widokach.", "Defaults to 2 on Brief pages and 4 elsewhere."), listOf("1", "2", "3", "4")),
    )),
    BuilderGroup(localizedText("Wygląd i rozmiar", "Appearance and size"), VIEW, false, listOf(
        BuilderField("exp_height", localizedText("Wysokość (dp)", "Height (dp)"), BuilderFieldType.INT, localizedText("Wysokość startowa 80–640 dp. Dla dodatku 40–240 dp. W Brief pierwszeństwo ma page_height.", "Initial height 80–640 dp, or 40–240 dp for attachments. Brief uses page_height first.")),
        BuilderField("exp_bg", "exp_bg", BuilderFieldType.COLOR, localizedText("Kolor tła, np. #101820. Wpisz host, aby odsłonić tło Wyspy i dopasować tekst do motywu hosta.", "Background color, e.g. #101820. Use host for the island background and theme text colors.")),
        BuilderField("exp_text_color", "exp_text_color", BuilderFieldType.COLOR, localizedText("Kolor tekstu.", "Text color.")),
        BuilderField("accent", "accent", BuilderFieldType.COLOR, localizedText("Kolor elementu, paska postępu i przycisków, np. #FF5722.", "Item, progress and button color, e.g. #FF5722.")),
    )),
    BuilderGroup(localizedText("Gesty", "Gestures"), ITEM, false, listOf(
        gesture("tap", localizedText("Dotknięcie", "Tap"), localizedText("Tap w pigułkę/linię. Domyślnie default (rozwija), a bez widoku rozwiniętego callback.", "Tap the pill or line. Defaults to expansion or callback if there is no expanded view.")),
        gesture("long_press", localizedText("Przytrzymanie", "Long press"), localizedText("Długie przytrzymanie. Domyślnie callback.", "Long press. Defaults to callback.")),
        gesture("expanded_tap", localizedText("Dotknięcie tła", "Background tap"), localizedText("Tap w tło widoku rozwiniętego. Domyślnie callback.", "Tap the expanded background. Defaults to callback.")),
        gesture("on_open", localizedText("Przy otwarciu", "On open"), localizedText("Akcje „otwórz” z hosta. Domyślnie callback.", "Host open actions. Defaults to callback.")),
        gesture("on_dismiss", localizedText("Po zamknięciu gestem", "On swipe dismissal"), localizedText("Uruchamia się po przesunięciu rozwiniętego elementu. Możesz wysłać callback, usunąć element lub połączyć akcje.", "Runs after swiping away an expanded item. Send a callback, remove the item or combine actions.")),
        gesture("on_shown", localizedText("Po wyświetleniu", "On shown"), localizedText("Widok rozwinięty się pojawił.", "Expanded view appeared.")),
        gesture("on_hidden", localizedText("Po ukryciu", "On hidden"), localizedText("Widok rozwinięty zniknął.", "Expanded view disappeared.")),
        gesture("on_expire", localizedText("Po wygaśnięciu", "On expiry"), localizedText("Element wygasł (expire_s).", "Item expired (expire_s).")),
        gesture("input_action", localizedText("Po wysłaniu tekstu", "On text submission"), localizedText("Co robi wysłanie pola exp_input. Domyślnie callback.", "Action when submitting exp_input. Defaults to callback.")),
    )),
    BuilderGroup(localizedText("Gesty i cykl życia widoku", "View gestures and lifecycle"), setOf("brief", "attach"), false, listOf(
        gesture("expanded_tap", localizedText("Dotknięcie tła", "Background tap"), localizedText("Tap w tło widoku. Domyślnie callback.", "Tap the background. Defaults to callback.")),
        gesture("on_shown", localizedText("Po wyświetleniu", "On shown"), localizedText("Strona została wczytana. Zdarzenie shown może wystąpić ponownie po ponownym utworzeniu strony.", "Page loaded. The shown event can repeat when the page is recreated.")),
        gesture("on_hidden", localizedText("Po ukryciu", "On hidden"), localizedText("Widok zniknął.", "View disappeared.")),
        gesture("on_expire", localizedText("Po wygaśnięciu", "On expiry"), localizedText("Element wygasł (expire_s).", "Item expired (expire_s).")),
        gesture("input_action", localizedText("Po wysłaniu tekstu", "On text submission"), localizedText("Co robi wysłanie pola exp_input.", "Action when submitting exp_input.")),
    )),
    BuilderGroup(localizedText("Wygaśnięcie opcji", "Option expiry"), setOf("option"), false, listOf(
        gesture("on_expire", localizedText("Po wygaśnięciu", "On expiry"), localizedText("Akcje po upływie expire_s. Callback wysyła %gesture=expire.", "Actions after expire_s. Callback sends %gesture=expire.")),
    )),
) }

internal val PRESETS: List<Pair<String, String>> by localized { listOf(
    localizedText("Latarka", "Flashlight") to """{"key":"latarka","emoji":"🔦","tap":"callback","long_press":"ignore","data":"latarka","expire_s":"3600"}""",
    localizedText("Usuń latarkę", "Remove flashlight") to """{"action":"remove","key":"latarka"}""",
    localizedText("Bateria", "Battery") to localizedText("""{"key":"bateria","emoji":"🔋","text":"15%","tone":"alert","line_start":"Bateria","line_end":"Podłącz ładowarkę","peek":"true","expire_s":"600"}""", """{"key":"bateria","emoji":"🔋","text":"15%","tone":"alert","line_start":"Battery","line_end":"Connect charger","peek":"true","expire_s":"600"}"""),
    "Timer" to localizedText("""{"key":"pizza","emoji":"🍕","text":"12:00","line_start":"Pizza","line_end":"Zostało 12 min","exp_title":"Pizza w piekarniku","exp_progress":"40","exp_buttons":"Dłużej=more;Gotowe=done@collapse@remove","data":"pizza-timer","peek":"true"}""", """{"key":"pizza","emoji":"🍕","text":"12:00","line_start":"Pizza","line_end":"12 min left","exp_title":"Pizza in the oven","exp_progress":"40","exp_buttons":"More time=more;Done=done@collapse@remove","data":"pizza-timer","peek":"true"}"""),
    "Stream" to localizedText("""{"key":"stream","emoji":"🎥","exp_emoji":"🎥","exp_title":"Stream","exp_body":"Wardęga rozpoczął streama!","exp_height":"140","priority_override":"15","expand":"true","dismissible":"true","expire_s":"3600","exp_buttons":"Włącz=youtube@remove;Później=later@collapse;Zamknij=@remove"}""", """{"key":"stream","emoji":"🎥","exp_emoji":"🎥","exp_title":"Stream","exp_body":"The stream has started!","exp_height":"140","priority_override":"15","expand":"true","dismissible":"true","expire_s":"3600","exp_buttons":"Watch=youtube@remove;Later=later@collapse;Close=@remove"}"""),
    localizedText("Notatka", "Note") to localizedText("""{"key":"notatka","emoji":"📝","text":"Notatka","exp_title":"Szybka notatka","exp_input":"Napisz...","exp_input_button":"Zapisz"}""", """{"key":"notatka","emoji":"📝","text":"Note","exp_title":"Quick note","exp_input":"Type here...","exp_input_button":"Save"}"""),
    localizedText("Brief · przyciski", "Brief · buttons") to localizedText("""{"kind":"brief","key":"dzis","title":"Dzisiaj","subtitle":"3 zadania","emoji":"📋","exp_buttons":"Odśwież=refresh;Gotowe=done@collapse","data":"lista-zadan"}""", """{"kind":"brief","key":"dzis","title":"Today","subtitle":"3 tasks","emoji":"📋","exp_buttons":"Refresh=refresh;Done=done@collapse","data":"lista-zadan"}"""),
    localizedText("Brief · kliknij i zwiń", "Brief · tap and collapse") to localizedText("""{"kind":"brief","key":"swiatlo","title":"Światło","subtitle":"Dotknij, aby przełączyć","emoji":"💡","brief_tap":"callback+collapse","data":"toggle-light"}""", """{"kind":"brief","key":"swiatlo","title":"Light","subtitle":"Tap to toggle","emoji":"💡","brief_tap":"callback+collapse","data":"toggle-light"}"""),
    localizedText("Dodatek", "Attachment") to localizedText("""{"kind":"attach","key":"tekst","match_title":"Nazwa utworu","exp_title":"Tekst piosenki","exp_height":"96"}""", """{"kind":"attach","key":"tekst","match_title":"Track title","exp_title":"Lyrics","exp_height":"96"}"""),
    localizedText("Brief · strony", "Brief · pages") to localizedText("""{"kind":"brief","key":"plan","title":"Plan dnia","emoji":"📋","exp_pages":[{"exp_title":"Rano","exp_body":"Przygotuj zadania"},{"exp_title":"Po południu","exp_body":"Sprawdź postępy"}],"on_page":"callback"}""", """{"kind":"brief","key":"plan","title":"Daily plan","emoji":"📋","exp_pages":[{"exp_title":"Morning","exp_body":"Prepare tasks"},{"exp_title":"Afternoon","exp_body":"Check progress"}],"on_page":"callback"}"""),
    localizedText("Pakiet · pigułka i Brief", "Batch · pill and Brief") to localizedText("""{"action":"batch","entries":[{"key":"status","text":"Gotowe"},{"kind":"brief","key":"plan","title":"Plan dnia"}]}""", """{"action":"batch","entries":[{"key":"status","text":"Done"},{"kind":"brief","key":"plan","title":"Daily plan"}]}"""),
    localizedText("Opcja", "Option") to localizedText("""{"kind":"option","key":"ciche","title":"Tryb cichy","checked":"false"}""", """{"kind":"option","key":"ciche","title":"Silent mode","checked":"false"}"""),
) }

internal fun modeLabel(mode: String): String = MODES.firstOrNull { it.first == mode }?.second ?: mode

private val BASIC_FIELDS = mapOf(
    "item" to setOf("key", "text", "emoji"),
    "brief" to setOf("key", "title", "subtitle", "emoji", "brief_tap"),
    "attach" to setOf("key", "match_title", "exp_title", "exp_body"),
    "option" to setOf("key", "title", "checked"),
    "action" to setOf("action", "kind", "key", "peek_ms", "entries", "token"),
)

// Index only static metadata. Draft values and visibility belong to each BuilderRules instance.
internal class ModeSchema(mode: String) {
    val groups = GROUPS.filter { mode in it.kinds }
    private val ordered = groups.flatMap { it.fields }
    val fields = ordered.associateBy { it.key }
    private val basicKeys = BASIC_FIELDS[mode].orEmpty()
    val basic = ordered.filter { it.key in basicKeys }
    val advanced = fields.keys - basicKeys
}

private val schemas by localized { MODES.associate { (mode, _) -> mode to ModeSchema(mode) } }

internal fun modeSchema(mode: String): ModeSchema = schemas[mode] ?: ModeSchema(mode)
