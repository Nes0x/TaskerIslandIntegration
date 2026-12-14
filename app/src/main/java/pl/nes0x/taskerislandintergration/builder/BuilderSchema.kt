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
    "callback" to localizedText("Powiadom Taskera o zdarzeniu, np. dotknięciu elementu. Przekazuje też identyfikator i dodatkowe dane.", "Send the gesture name, item type, key and data to Tasker."),
    "collapse" to localizedText("Zwiń rozwinięty panel lub otwartą stronę Brief, bez usuwania zapisanego elementu.", "Collapse the island for an item or an open Brief page."),
    "ignore" to localizedText("Nie wykonuj własnej akcji Tasker Island Integration. Standardowe gesty Essentials pozostają dostępne.", "Skip this action. Used alone, this gesture runs no provider actions."),
    "default" to localizedText("Pozostaw standardową reakcję Essentials: otwarcie widoku pigułki lub strony karty Brief.", "Use Essentials defaults. Expand a pill with a view or open a Brief card."),
    "expand" to localizedText("Rozwiń ten element. Wpisz expand:klucz, aby rozwinąć inny element. Z pigułki pojedyncze expand:brief otwiera przegląd Brief.", "Expand this item. Use expand:key for a different item. From a pill, expand:brief alone opens the Brief overview."),
    "dismiss" to localizedText("Zamknij bieżący widok lub stronę Brief. Element pozostanie zapisany i może wrócić na wyspę.", "Close the current item or Brief page without deleting it."),
    "remove" to localizedText("Usuń element z zapisanej konfiguracji wyspy.", "Remove this item and update Essentials."),
    "peek" to localizedText("Pokaż linię bieżącego elementu. Limit Essentials to jedno żądanie na 10 s.", "Show the current line. Essentials allows one request every 10 seconds."),
    "keep_alive" to localizedText("Przedłuż wyświetlanie aktywnego panelu, odkładając jego automatyczne zwinięcie.", "Delay automatic collapse."),
    "clear" to localizedText("Usuń wszystkie zapisane elementy, karty, dodatki i opcje.", "Remove all saved items, cards, attachments and options."),
    "open_app" to localizedText("Otwórz aplikację Tasker Island Integration, jeśli włączono na to zgodę. Bez zgody wyślij zdarzenie do Taskera.", "Open Tasker Island Integration if allowed in Settings. Otherwise send an event."),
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
        BuilderField("action", localizedText("Polecenie", "Command"), BuilderFieldType.CHOICE, localizedText("Wybierz, co chcesz zrobić z elementami wyspy, np. rozwinąć pigułkę lub usunąć kartę.", "Choose what to do with island items, such as expanding a pill or removing a card."),
            listOf("remove", "clear", "expand", "collapse", "dismiss", "peek", "keep_alive", "republish", "open_app", "batch")),
        BuilderField("kind", localizedText("Rodzaj elementu", "Item type"), BuilderFieldType.CHOICE, localizedText("Wybierz rodzaj elementu, którego dotyczy polecenie. Domyślnie jest to pigułka. Przy usuwaniu wszystkich puste pole obejmuje wszystkie rodzaje.", "Choose the type of item to control. Defaults to a pill. For Remove all, leave blank to include every type."), listOf("item", "brief", "attach", "option")),
        BuilderField("key", localizedText("Identyfikator", "Identifier"), BuilderFieldType.TEXT, localizedText("Podaj identyfikator elementu, na którym chcesz wykonać polecenie.", "Enter the identifier of the item you want to control.")),
        BuilderField("entries", localizedText("Elementy do wysłania", "Items to send"), BuilderFieldType.MULTI, localizedText("Dodaj od 1 do 23 elementów, które zostaną zapisane i wysłane razem.", "Add 1–23 items to save and publish together.")),
        BuilderField("peek_ms", localizedText("Czas wyświetlania linii (ms)", "Line duration (ms)"), BuilderFieldType.INT, localizedText("Od 1000 do 8000 ms (1–8 sekund). Wpisz 0, aby użyć czasu ustawionego w Essentials.", "1000–8000 ms (1–8 seconds). Enter 0 to use the Essentials duration.")),
        BuilderField("token", localizedText("Token dostępu", "Access token"), BuilderFieldType.TEXT, localizedText("Wymagany dla intencji API, chyba że świadomie włączono tryb otwarty.", "Required for API intents unless open mode is explicitly enabled.")),
    )),
    BuilderGroup(localizedText("Ogólne", "General"), NOT_ACTION, true, listOf(
        BuilderField("key", localizedText("Identyfikator", "Identifier"), BuilderFieldType.TEXT, localizedText("Nadaj elementowi nazwę, np. bateria. Użyj tego samego identyfikatora, aby go później zaktualizować. Do 40 znaków; puste pole oznacza default.", "Give the item an ID, such as battery. Reuse it to update the same item. Up to 40 characters; blank means default.")),
        BuilderField("data", localizedText("Dodatkowe dane dla Taskera", "Extra data for Tasker"), BuilderFieldType.TEXT, localizedText("Wpisz np. nazwę zadania lub własny tekst. Tasker otrzyma go w zmiennej %data przy zdarzeniach wysyłanych przez element.", "Enter a task name or other text. Tasker receives it as %data in events sent by this item.")),
    )),
    BuilderGroup(localizedText("Aktualizacja i czas ważności", "Updates and expiry"), NOT_ACTION, false, listOf(
        BuilderField("expire_s", localizedText("Usuń po czasie (s)", "Remove after (s)"), BuilderFieldType.INT, localizedText("Po tylu sekundach element zostanie usunięty z zapisanych elementów, a nie tylko zwinięty. Przy aktualizacji częściowej 0 anuluje termin, a puste pole go zachowuje.", "Remove the saved item after this many seconds, rather than just collapsing it. During a partial update, 0 cancels the expiry and blank retains it.")),
        BuilderField("merge", localizedText("Aktualizuj tylko wybrane ustawienia", "Update supplied fields only"), BuilderFieldType.BOOL, localizedText("Włącz, aby zmienić tylko podane ustawienia istniejącego elementu. Wyłącz, aby zastąpić jego konfigurację.", "Enable to change only the supplied settings of an existing item. Disable to replace its configuration.")),
        BuilderField("token", localizedText("Token dostępu", "Access token"), BuilderFieldType.TEXT, localizedText("Wymagany dla intencji API, chyba że świadomie włączono tryb otwarty.", "Required for API intents unless open mode is explicitly enabled.")),
    )),
    BuilderGroup(localizedText("Pigułka", "Pill"), ITEM, true, listOf(
        BuilderField("emoji", localizedText("Ikona emoji", "Emoji icon"), BuilderFieldType.TEXT, localizedText("Emoji widoczne na pigułce, np. 🔋. Bez ikony i tekstu pojawi się kropka.", "Emoji displayed on the pill, such as 🔋. Without an icon or text, a dot appears.")),
        BuilderField("icon_b64", localizedText("Własna ikona (Base64)", "Custom icon (Base64)"), BuilderFieldType.MULTI, localizedText("Wklej obraz PNG zakodowany w Base64. Zastąpi ikonę emoji na pigułce.", "Paste a Base64-encoded PNG to replace the pill emoji.")),
        BuilderField("text", localizedText("Tekst pigułki", "Pill text"), BuilderFieldType.TEXT, localizedText("Krótka informacja widoczna przy kamerze, np. 85% lub %BATT. Do 32 znaków. Pigułka mieści łącznie dwie zwykłe komórki, w tym ikonę.", "Short information next to the camera, such as 85% or %BATT. Up to 32 characters. The standard pill has two cells including the icon.")),
        BuilderField("text2", localizedText("Drugi tekst", "Second text"), BuilderFieldType.TEXT, localizedText("Dodatkowa informacja na pigułce, do 32 znaków. Jest dostępna, gdy ikona i pierwszy tekst nie zajmują już obu komórek.", "Additional pill text, up to 32 characters. Available when the icon and first text do not already occupy both cells.")),
        BuilderField("tone", localizedText("Domyślny kolor ikon", "Default icon tint"), BuilderFieldType.CHOICE, localizedText("Ustaw wspólny sposób kolorowania ikon. Możesz go zmienić osobno dla ikony pigułki, linii i własnych komórek.", "Set the default icon tint. Override it for the pill icon, line or custom cells."), TONES),
        BuilderField("text_tone", localizedText("Kolor pierwszego tekstu", "First text tint"), BuilderFieldType.CHOICE, localizedText("Ustawienie dla zgodnych wersji Essentials. Obecna wersja wyświetla tekst w kolorze swojego motywu, więc ta opcja może nie zmienić wyglądu.", "For compatible Essentials versions. The current version uses its theme's text color, so this setting may not affect appearance."), TONES),
        BuilderField("text2_tone", localizedText("Kolor drugiego tekstu", "Second text tint"), BuilderFieldType.CHOICE, localizedText("Ustawienie dla zgodnych wersji Essentials. Obecna wersja wyświetla tekst w kolorze swojego motywu, więc ta opcja może nie zmienić wyglądu.", "For compatible Essentials versions. The current version uses its theme's text color, so this setting may not affect appearance."), TONES),
        BuilderField("icon_tone", localizedText("Kolor ikony pigułki", "Pill icon tint"), BuilderFieldType.CHOICE, localizedText("Ustaw kolor ikony niezależnie od domyślnego koloru ikon.", "Set the pill icon tint independently of the default icon tint."), TONES),
        BuilderField("solo_only", localizedText("Tekst tylko przy jednej pigułce", "First text only when alone"), BuilderFieldType.BOOL, localizedText("Pierwszy tekst pojawi się tylko wtedy, gdy ten element jest wyświetlany samodzielnie na wyspie.", "Show the first text only when this item is displayed alone on the island.")),
        BuilderField("text2_solo_only", localizedText("Drugi tekst tylko przy jednej pigułce", "Second text only when alone"), BuilderFieldType.BOOL, localizedText("Drugi tekst pojawi się tylko wtedy, gdy ten element jest wyświetlany samodzielnie na wyspie.", "Show the second text only when this item is displayed alone on the island.")),
        BuilderField("icon_solo_only", localizedText("Ikona tylko przy jednej pigułce", "Icon only when alone"), BuilderFieldType.BOOL, localizedText("Ikona pojawi się tylko wtedy, gdy ten element jest wyświetlany samodzielnie na wyspie.", "Show the icon only when this item is displayed alone on the island.")),
        BuilderField("compact_visible", localizedText("Pokaż pigułkę", "Show pill"), BuilderFieldType.BOOL, localizedText("Wyłącz, jeśli element ma nie zajmować miejsca przy kamerze. Nadal możesz pokazać jego linię lub rozwinąć go poleceniem.", "Turn off to keep this item out of the compact island. You can still request its line or expanded view.")),
        BuilderField("placement", localizedText("Położenie pigułki", "Placement"), BuilderFieldType.CHOICE, localizedText("Przypięta: bliżej kamery. Dynamiczna: miejsce dobiera Essentials na podstawie innych elementów i dostępnej przestrzeni.", "Pinned: positioned closer to the camera. Dynamic: Essentials chooses placement based on other items and available space."), listOf("dynamic", "pinned")),
        BuilderField("priority", localizedText("Priorytet wyświetlania", "Priority"), BuilderFieldType.INT, localizedText("Decyduje, które elementy mają pierwszeństwo, gdy brakuje miejsca. Niższa liczba oznacza wyższy priorytet. Domyślnie 30; kolejność ustawiona w Essentials ma pierwszeństwo.", "Determines which items take priority when space is limited. Lower is higher priority. Default 30; the Essentials user order takes precedence.")),
        BuilderField("priority_override", localizedText("Tymczasowe pierwszeństwo", "Override priority"), BuilderFieldType.INT, localizedText("Użyj np. 15, aby nadać elementowi chwilowo wyższy priorytet niż wynika z kolejności ustawionej w Essentials. Niższa liczba oznacza wyższy priorytet.", "Use e.g. 15 to temporarily override the Essentials user order. Lower numbers have higher priority.")),
        BuilderField("dismissible", localizedText("Zamykanie gestem", "Allow swipe dismissal"), BuilderFieldType.BOOL, localizedText("Pozwala zamknąć rozwinięty widok przeciągnięciem. Sam gest nie usuwa zapisanego elementu; możesz ustawić osobną akcję po zamknięciu.", "Allow swiping away the expanded view. The gesture alone does not delete the saved item; configure a separate dismissal action if needed.")),
    )),
    BuilderGroup(localizedText("Własny układ pigułki", "Custom pill layout"), ITEM, false, listOf(
        BuilderField("compact_cells", localizedText("Własne komórki pigułki", "Custom pill cells"), BuilderFieldType.MULTI,
            localizedText("Ułóż jedną lub dwie komórki. Każda może zawierać tekst i ikonę razem. Własny układ zastępuje zwykły tekst i ikonę pigułki.", "Create one or two cells, each able to combine text and an icon. The custom layout replaces the standard pill text and icon.")),
    )),
    BuilderGroup(localizedText("Linia i automatyczne wyświetlanie", "Line and actions after sending"), ITEM, false, listOf(
        BuilderField("line_visible", localizedText("Pokaż linię", "Show line"), BuilderFieldType.BOOL, localizedText("Linia to krótki, szerszy pasek z informacją przy kamerze. Wyłączenie ukrywa własną treść linii i blokuje jej automatyczne wyświetlenie.", "The line is a short, wider information bar by the camera. Turn off to hide custom line content and disable peek.")),
        BuilderField("line_tone", localizedText("Kolor ikony linii", "Line icon tint"), BuilderFieldType.CHOICE, localizedText("Zmień kolor ikony na szerszym pasku. Bez własnego ustawienia używany jest domyślny kolor ikon.", "Change the icon tint in the wider bar. Without an override, the default icon tint is used."), TONES),
        BuilderField("line_emoji", localizedText("Ikona emoji linii", "Line emoji"), BuilderFieldType.TEXT, localizedText("Osobna ikona na pasku. Puste pole pozostawia ikonę pigułki.", "Separate emoji on the line. Leave blank to use the pill icon.")),
        BuilderField("line_icon_b64", localizedText("Własna ikona linii (Base64)", "Base64 line icon"), BuilderFieldType.MULTI, localizedText("Własny obraz PNG na pasku zastępuje emoji linii. Bez niego pozostaje emoji linii lub ikona pigułki.", "A custom Base64 PNG replaces the line emoji. Without it, the line emoji or pill icon is used.")),
        BuilderField("line_start", localizedText("Tekst po lewej stronie linii", "Line start"), BuilderFieldType.TEXT, localizedText("Treść po lewej stronie paska, do 120 znaków. Domyślnie tekst pigułki.", "Text on the left of the line, up to 120 characters. Defaults to the pill text.")),
        BuilderField("line_end", localizedText("Tekst po prawej stronie linii", "Line end"), BuilderFieldType.TEXT, localizedText("Dodatkowa informacja po prawej stronie paska, do 120 znaków.", "Extra information on the right of the line, up to 120 characters.")),
        BuilderField("peek", localizedText("Pokaż linię po wysłaniu", "Peek after sending"), BuilderFieldType.BOOL, localizedText("Po wysłaniu konfiguracji poproś Essentials o krótkie pokazanie linii. Limit: raz na 10 sekund. Nie działa razem z automatycznym rozwinięciem.", "Request a brief line display after sending the configuration. Limit: once per 10 seconds. Automatic expansion takes precedence.")),
        BuilderField("peek_ms", localizedText("Czas wyświetlania linii (ms)", "Line duration (ms)"), BuilderFieldType.INT, localizedText("Od 1000 do 8000 ms (1–8 sekund). Wpisz 0, aby użyć czasu ustawionego w Essentials.", "1000–8000 ms (1–8 seconds). Enter 0 to use the Essentials duration.")),
        BuilderField("expand", localizedText("Rozwiń po wysłaniu", "Expand after sending"), BuilderFieldType.BOOL, localizedText("Po wysłaniu konfiguracji od razu pokaż duży widok. Wymaga włączonego widoku rozwiniętego; limit raz na 30 sekund.", "Request the expanded view immediately after sending. Requires an expanded view; limit once per 30 seconds.")),
    )),
    BuilderGroup(localizedText("Karta Brief", "Brief card"), setOf("brief"), true, listOf(
        BuilderField("title", localizedText("Tytuł karty", "Card title"), BuilderFieldType.TEXT, localizedText("Maks. 32 znaki w wierszu karty.", "Up to 32 characters in the card row.")),
        BuilderField("subtitle", localizedText("Podtytuł", "Subtitle"), BuilderFieldType.TEXT, localizedText("Maks. 120 znaków w wierszu karty.", "Up to 120 characters in the card row.")),
    )),
    BuilderGroup(localizedText("Wygląd karty Brief", "Brief row appearance"), setOf("brief"), false, listOf(
        BuilderField("emoji", localizedText("Ikona emoji", "Emoji icon"), BuilderFieldType.TEXT, localizedText("Emoji po lewej stronie karty, np. 📅.", "Emoji on the left of the card, such as 📅.")),
        BuilderField("icon_b64", localizedText("Własna ikona (Base64)", "Custom icon (Base64)"), BuilderFieldType.MULTI, localizedText("Wklej obraz PNG zakodowany w Base64. Zastąpi emoji po lewej stronie karty.", "Paste a Base64-encoded PNG to replace the emoji on the left of the card.")),
        BuilderField("trailing_text", localizedText("Tekst po prawej", "Right-side text"), BuilderFieldType.TEXT, localizedText("Tekst z prawej, max 16 znaków.", "Right text, up to 16 characters.")),
        BuilderField("trailing_emoji", localizedText("Ikona emoji po prawej", "Right-side emoji icon"), BuilderFieldType.TEXT, localizedText("Ikona z prawej.", "Right icon.")),
        BuilderField("trailing_icon_b64", localizedText("Własna ikona po prawej (Base64)", "Custom right icon (Base64)"), BuilderFieldType.MULTI, localizedText("Ikona z prawej jako Base64.", "Base64 right icon.")),
        BuilderField("tone", localizedText("Kolor ikony po lewej", "Left icon tint"), BuilderFieldType.CHOICE, localizedText("Zmień kolor lewej ikony karty. Tekst nadal korzysta z motywu Essentials.", "Change the tint of the card's left icon. Text still follows the Essentials theme."), TONES),
        BuilderField("trailing_tone", localizedText("Kolor ikony po prawej", "Right icon tint"), BuilderFieldType.CHOICE, localizedText("Odcień ikony po prawej. Tekst używa kolorów Essentials.", "Right icon tint. Text uses Essentials colors."), TONES),
        BuilderField("text", localizedText("Tytuł zastępczy", "Fallback title"), BuilderFieldType.TEXT, localizedText("Pojawi się, gdy nie ustawisz tytułu karty. Do 32 znaków.", "Shown when the card title is missing. Up to 32 characters.")),
    )),
    BuilderGroup(localizedText("Otwieranie karty Brief", "Brief tap and page"), setOf("brief"), true, listOf(
        BuilderField("page", localizedText("Włącz stronę karty", "Enable card page"), BuilderFieldType.BOOL, localizedText("Włącz, aby dotknięcie karty Brief otwierało jej stronę z treścią i przyciskami. Wyłącz, aby karta tylko pokazywała informacje bez akcji po dotknięciu. Domyślnie włączone.", "Enable to open the Brief card page with content and buttons on tap. Disable for an informational card without tap actions. Enabled by default.")),
        gesture("brief_tap", localizedText("Po dotknięciu karty", "On card tap"), localizedText("Wybierz, co ma się stać po otwarciu strony karty. Możesz tylko pokazać stronę, powiadomić Taskera lub powiadomić go i zwinąć Brief.", "Choose what happens after the card page opens: show it, notify Tasker, or notify Tasker and collapse Brief.")),
        BuilderField("page_header", localizedText("Użyj tytułu i podtytułu karty", "Use card header"), BuilderFieldType.BOOL, localizedText("Jeśli strona nie ma własnego tytułu lub opisu, przejmie brakującą treść z karty. Domyślnie włączone.", "Fill a missing page title or description using the card content. Enabled by default.")),
        BuilderField("page_height", localizedText("Wysokość startowa strony", "Initial page height"), BuilderFieldType.INT, localizedText("80–640 dp. Essentials dostosuje rozmiar po wczytaniu treści.", "80–640 dp. Essentials adjusts the size after loading the content.")),
    )),
    BuilderGroup(localizedText("Dodatek pod odtwarzaczem", "Attachment below player"), setOf("attach"), true, listOf(
        BuilderField("match_title", localizedText("Dopasuj do tytułu utworu", "Track title"), BuilderFieldType.TEXT, localizedText("Podaj tytuł utworu, dla którego ma pojawić się panel. Puste pole działa jako dodatek zapasowy, gdy żaden inny dodatek nie pasuje.", "Enter the track title this panel should appear for. Leave blank for a fallback attachment when no other attachment matches.")),
        BuilderField("beat_ms", localizedText("Tempo pulsowania poświaty (ms)", "Glow period (ms)"), BuilderFieldType.DECIMAL, localizedText("Czas jednego cyklu poświaty: 250–2000 ms. Mniejsza wartość daje szybsze pulsowanie.", "Glow cycle duration: 250–2000 ms. A smaller value produces faster pulsing.")),
        BuilderField("beat_offset_ms", localizedText("Przesunięcie rytmu poświaty (ms)", "Glow beat offset (ms)"), BuilderFieldType.DECIMAL, localizedText("Przesuń moment pulsowania względem ustawionego rytmu, np. aby lepiej dopasować go do muzyki.", "Shift the timing of the pulse relative to its period, e.g. to align it better with music.")),
        BuilderField("moving_lights", localizedText("Animowana poświata", "Moving lights"), BuilderFieldType.BOOL, localizedText("Wyłącz, aby poświata pozostała nieruchoma.", "Turn off to keep the glow stationary.")),
    )),
    BuilderGroup(localizedText("Opcja", "Option"), setOf("option"), true, listOf(
        BuilderField("title", localizedText("Nazwa przełącznika", "Switch label"), BuilderFieldType.TEXT, localizedText("Napis przy przełączniku, maks. 48 znaków.", "Switch label, up to 48 characters.")),
        BuilderField("text", localizedText("Nazwa zastępcza", "Fallback title"), BuilderFieldType.TEXT, localizedText("Pojawi się, gdy nie ustawisz nazwy przełącznika. Jeśli oba pola są puste, użyty zostanie identyfikator.", "Shown when the switch label is missing. If both fields are blank, the identifier is used.")),
        BuilderField("checked", localizedText("Stan początkowy przełącznika", "Initial state"), BuilderFieldType.BOOL, localizedText("Określ, czy przełącznik ma być włączony po dodaniu. Domyślnie wyłączony. Zmiana przez użytkownika wysyła zdarzenie do Taskera.", "Choose whether the switch starts on. Off by default. User changes send an event to Tasker.")),
    )),
    BuilderGroup(localizedText("Widok elementu", "Item view"), ITEM, false, listOf(
        BuilderField("expanded", localizedText("Widok rozwinięty", "Expanded view"), BuilderFieldType.BOOL, localizedText("Włącz większy panel, który można otworzyć po dotknięciu pigułki lub poleceniem. Możesz dodać do niego tekst, obraz, postęp i przyciski.", "Enable a larger panel that can open on a pill tap or command. Add text, images, progress and buttons.")),
    )),
    BuilderGroup(localizedText("Czas po rozwinięciu", "Expansion timer"), ITEM, false, listOf(
        BuilderField("expanded_timeout_s", localizedText("Automatyczne zwinięcie (s)", "Expanded duration (s)"), BuilderFieldType.INT,
            localizedText("Po tylu sekundach od rozwinięcia widok wykona ustawioną akcję. Domyślnie się zwinie. Puste pole używa czasu Essentials; 0 wyłącza odliczanie.", "After this many seconds from expansion, run the configured action. By default the view collapses. Blank uses the Essentials duration; 0 disables the timer.")),
        gesture("on_timeout", localizedText("Po upływie czasu", "On timeout"), localizedText("Wybierz, co ma się stać po zakończeniu odliczania widoku, np. zwinąć go lub wysłać zdarzenie do Taskera. Bez własnej akcji widok się zwinie.", "Choose what happens when the view timer ends, such as collapsing or notifying Tasker. Without a custom action, the view collapses.")),
    )),
    BuilderGroup(localizedText("Treść widoku", "View content"), VIEW, false, listOf(
        BuilderField("exp_emoji", localizedText("Duża ikona emoji", "Large emoji icon"), BuilderFieldType.TEXT, localizedText("Duże emoji na górze.", "Large emoji at the top.")),
        BuilderField("exp_title", localizedText("Tytuł widoku", "View title"), BuilderFieldType.TEXT, localizedText("Nagłówek większego panelu, wyświetlany pogrubionym tekstem.", "Bold heading in the larger panel.")),
        BuilderField("exp_body", localizedText("Treść widoku", "View description"), BuilderFieldType.MULTI, localizedText("Główna treść panelu. Możesz wpisać dłuższy opis lub zmienne Taskera, np. aktualną temperaturę.", "Main panel content. Enter a longer description or Tasker variables, such as the current temperature.")),
        BuilderField("exp_image_b64", localizedText("Obraz widoku (Base64)", "View image (Base64)"), BuilderFieldType.MULTI, localizedText("Obraz w Base64, wysokość do 180 dp.", "Base64 image up to 180 dp high.")),
        BuilderField("exp_progress", localizedText("Postęp (%)", "Progress (%)"), BuilderFieldType.INT, localizedText("Wartość paska postępu od 0 do 100, np. poziom baterii lub postęp zadania.", "Progress bar value from 0 to 100, e.g. battery level or task progress.")),
        BuilderField("exp_progress_label", localizedText("Podpis postępu", "Progress label"), BuilderFieldType.TEXT, localizedText("Podpis nad paskiem (tylko z ustawionym postępem).", "Label above the bar (requires a progress value).")),
        BuilderField("exp_rows", localizedText("Wiersze informacji", "Information rows"), BuilderFieldType.ROWS, localizedText("Dodaj pary nazw i wartości, np. Temperatura — 21°C.", "Add label/value pairs, e.g. Temperature — 21°C.")),
        BuilderField("exp_pages", localizedText("Strony widoku", "Content pages"), BuilderFieldType.MULTI, localizedText("Dodaj do 8 stron, między którymi można przechodzić przyciskami. Każda może mieć własny tytuł, tekst, obraz, postęp, emoji i wiersze.", "Add up to eight pages navigated with buttons. Each can have its own title, text, image, progress, emoji and rows.")),
        gesture("on_page", localizedText("Po zmianie strony", "On page change"), localizedText("Wybierz akcję wykonywaną po przejściu na inną stronę. Wysłanie zdarzenia przekazuje numer strony do Taskera w %value.", "Choose an action after navigating to another page. Sending an event passes the page number to Tasker in %value.")),
        BuilderField("exp_input", localizedText("Podpowiedź w polu tekstowym", "Text input hint"), BuilderFieldType.TEXT, localizedText("Wpisz np. Dodaj notatkę, aby dodać pole tekstowe do panelu. Zatwierdzony tekst trafia do Taskera w %value przy wysłaniu zdarzenia.", "Enter e.g. Add a note to add an input field to the panel. When an event is sent, the submitted text reaches Tasker as %value.")),
        BuilderField("exp_input_button", localizedText("Napis na przycisku pola tekstowego", "Text input button label"), BuilderFieldType.TEXT, localizedText("Napis na przycisku pola (domyślnie OK).", "Input button label (defaults to OK).")),
        BuilderField("input_clear", localizedText("Wyczyść tekst po wysłaniu", "Clear after sending"), BuilderFieldType.BOOL, localizedText("Domyślnie pole jest czyszczone po zatwierdzeniu. Wyłącz, aby zachować wpisany tekst.", "The input is cleared after submission by default. Disable to retain the entered text.")),
    )),
    BuilderGroup(localizedText("Przyciski", "Buttons"), VIEW, false, listOf(
        BuilderField("exp_buttons", localizedText("Przyciski widoku", "View buttons"), BuilderFieldType.BUTTONS),
        BuilderField("exp_button_columns", localizedText("Przyciski w wierszu", "Buttons per row"), BuilderFieldType.CHOICE, localizedText("Domyślnie 2 na stronie Brief i 4 w pozostałych widokach.", "Defaults to 2 on Brief pages and 4 elsewhere."), listOf("1", "2", "3", "4")),
    )),
    BuilderGroup(localizedText("Wygląd i rozmiar", "Appearance and size"), VIEW, false, listOf(
        BuilderField("exp_height", localizedText("Wysokość (dp)", "Height (dp)"), BuilderFieldType.INT, localizedText("Początkowa wysokość widoku: 80–640 dp, a dla dodatku audio 40–240 dp. W Brief ustawiona osobno wysokość strony ma pierwszeństwo.", "Initial view height: 80–640 dp, or 40–240 dp for audio attachments. A separate Brief page height takes precedence.")),
        BuilderField("exp_bg", localizedText("Kolor tła widoku", "View background color"), BuilderFieldType.COLOR, localizedText("Wpisz kolor, np. #101820. Wpisz host, aby użyć tła wyspy oraz kolorów tekstu z motywu Essentials.", "Enter a color such as #101820. Enter host to use the island background and Essentials theme text colors.")),
        BuilderField("exp_text_color", localizedText("Kolor tekstu widoku", "View text color"), BuilderFieldType.COLOR, localizedText("Wpisz kolor tekstu, np. #FFFFFF dla białego.", "Enter a text color, e.g. #FFFFFF for white.")),
        BuilderField("accent", localizedText("Kolor akcentu", "Accent color"), BuilderFieldType.COLOR, localizedText("Kolor elementu, paska postępu i przycisków, np. #FF5722.", "Item, progress and button color, e.g. #FF5722.")),
    )),
    BuilderGroup(localizedText("Gesty", "Gestures"), ITEM, false, listOf(
        gesture("tap", localizedText("Dotknięcie pigułki lub linii", "Tap"), localizedText("Wybierz reakcję na dotknięcie. Domyślnie pigułka otwiera większy widok, a bez niego wysyła zdarzenie do Taskera.", "Choose what happens on tap. By default, open the expanded view if available or send an event to Tasker.")),
        gesture("long_press", localizedText("Dłuższe przytrzymanie", "Long press"), localizedText("Akcja wykonywana po przytrzymaniu elementu. Domyślnie wysyła zdarzenie do Taskera. Gest ustawiony w Essentials ma pierwszeństwo.", "Action when holding the item. Sends an event to Tasker by default. A long-press gesture set in Essentials takes precedence.")),
        gesture("expanded_tap", localizedText("Dotknięcie tła widoku", "Background tap"), localizedText("Reakcja na dotknięcie tła rozwiniętego panelu, poza przyciskami. Domyślnie wysyła zdarzenie do Taskera.", "Action on tapping the expanded panel background, outside buttons. Sends an event to Tasker by default.")),
        gesture("on_open", localizedText("Polecenie otwarcia z Essentials", "On open"), localizedText("Reakcja, gdy Essentials przekaże elementowi akcję otwarcia. To inne zdarzenie niż samo pojawienie się widoku. Domyślnie powiadamia Taskera.", "Action when Essentials delegates an open request. This differs from the view becoming visible. Notifies Tasker by default.")),
        gesture("on_dismiss", localizedText("Po zamknięciu gestem", "On swipe dismissal"), localizedText("Wybierz reakcję po zamknięciu rozwiniętego widoku gestem. Bez akcji usunięcia element pozostaje zapisany i może wrócić na wyspę.", "Choose what happens after the expanded view is swiped away. Without a remove action, the item stays saved and can return to the island.")),
        gesture("on_shown", localizedText("Po pojawieniu się widoku", "On shown"), localizedText("Wykonaj akcję, gdy rozwinięty panel zostanie wyświetlony. Możesz np. powiadomić Taskera, aby odświeżył dane.", "Run an action when the expanded panel appears, e.g. notify Tasker to refresh data.")),
        gesture("on_hidden", localizedText("Po zniknięciu widoku", "On hidden"), localizedText("Wykonaj akcję, gdy rozwinięty panel zniknie. Nie oznacza to usunięcia zapisanego elementu.", "Run an action when the expanded panel disappears. This does not mean the saved item was deleted.")),
        gesture("on_expire", localizedText("Po automatycznym usunięciu", "On expiry"), localizedText("Wybierz akcję wykonywaną po upływie czasu ważności elementu, np. powiadomienie Taskera.", "Choose an action when the item's lifetime expires, e.g. notify Tasker.")),
        gesture("input_action", localizedText("Po zatwierdzeniu tekstu", "On text submission"), localizedText("Wybierz reakcję na zatwierdzenie pola tekstowego. Domyślnie wysyła wpisany tekst do Taskera.", "Choose what happens when input is submitted. Sends the entered text to Tasker by default.")),
    )),
    BuilderGroup(localizedText("Gesty i zdarzenia widoku", "View gestures and lifecycle"), setOf("brief", "attach"), false, listOf(
        gesture("expanded_tap", localizedText("Dotknięcie tła widoku", "Background tap"), localizedText("Reakcja na dotknięcie tła panelu, poza przyciskami. Domyślnie wysyła zdarzenie do Taskera.", "Action on tapping the panel background, outside buttons. Sends an event to Tasker by default.")),
        gesture("on_shown", localizedText("Po pojawieniu się widoku", "On shown"), localizedText("Wykonaj akcję po wczytaniu panelu. Może wykonać się ponownie, jeśli Essentials ponownie utworzy widok.", "Run an action when the panel loads. It may run again if Essentials recreates the view.")),
        gesture("on_hidden", localizedText("Po zniknięciu widoku", "On hidden"), localizedText("Wykonaj akcję, gdy panel zniknie. Nie oznacza to usunięcia zapisanego elementu.", "Run an action when the panel disappears. This does not mean the saved item was deleted.")),
        gesture("on_expire", localizedText("Po automatycznym usunięciu", "On expiry"), localizedText("Wybierz akcję wykonywaną po upływie czasu ważności elementu, np. powiadomienie Taskera.", "Choose an action when the item's lifetime expires, e.g. notify Tasker.")),
        gesture("input_action", localizedText("Po zatwierdzeniu tekstu", "On text submission"), localizedText("Wybierz reakcję na zatwierdzenie pola tekstowego. Domyślnie wysyła wpisany tekst do Taskera.", "Choose what happens when input is submitted. Sends the entered text to Tasker by default.")),
    )),
    BuilderGroup(localizedText("Czas ważności przełącznika", "Option expiry"), setOf("option"), false, listOf(
        gesture("on_expire", localizedText("Po automatycznym usunięciu", "On expiry"), localizedText("Wybierz akcję po usunięciu przełącznika z powodu upływu czasu ważności.", "Choose an action when the switch is removed because its lifetime expired.")),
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
