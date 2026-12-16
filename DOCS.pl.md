# Sterowanie Tasker Island Integration

[English](DOCS.md) · **Polski** · [Szybki start](README.pl.md)

[Bloki i zmienne wtyczki Taskera](README.pl.md#wtyczka-taskera)

## Wysyłanie i odbieranie

Tasker wysyła **System → Send Intent** z Action `pl.nes0x.taskerislandintergration.SEND`, Package `pl.nes0x.taskerislandintergration`, Class `pl.nes0x.taskerislandintergration.SendReceiver`, Target **Broadcast Receiver**. Pola wpisuje się jako `nazwa:wartość` albo w jednym Extra `json:{…}`. JSON może zawierać liczby, wartości logiczne i tablice. Pola w JSON mają pierwszeństwo przed osobnymi extras. `true`, `1`, `yes` i `tak` włączają zwykłe opcje logiczne, a `false` wyłącza opcje domyślnie włączone.
Przy pierwszym użyciu aplikacja generuje token API; przykłady pomijają go dla czytelności.
Dołącz token jako osobny Extra `token` albo pole głównego obiektu JSON. Konfiguracje wtyczki
zapisują aktualny token automatycznie, ale zapisane wcześniej akcje trzeba edytować i zapisać ponownie.

Profil **Event → System → Intent Received** nasłuchuje `pl.nes0x.taskerislandintergration.TAPPED`.
W trybie bezpiecznym zdarzenia są wysyłane jawnie tylko do Taskera, ale inna aplikacja nadal
może podszyć się pod publiczną akcję `TAPPED`. Włączenie **Zezwalaj na niezaufane intencje bez
tokenu** przywraca globalne rozgłaszanie, dzięki czemu każda aplikacja może też odczytać
autentyczne extras zdarzeń, w tym `data`.

| Zmienna | Znaczenie |
|---|---|
| `%kind` | `item`, `brief`, `attach` lub `option` |
| `%key` | Identyfikator elementu |
| `%gesture` | `tap`, `long`, `expanded_tap`, `open`, `button`, `input`, `shown`, `hidden`, `timeout`, `dismiss`, `expire`, `page` lub `option` |
| `%id` | Id przycisku lub przełącznika |
| `%value` | Wartość przycisku, tekst z pola, numer strony od 1 lub `true`/`false` z przełącznika |
| `%data` | Dane elementu z pola `data`, przydatne do filtrowania zdarzeń w Taskerze |

## Karty Brief

### Kliknięcie i strona

| Pole | Działanie |
|---|---|
| `title`, `text`, `subtitle` | Tytuł karty do 32 znaków. Puste `title` używa `text`. Podtytuł do 120 znaków |
| `emoji`, `icon_b64`, `tone` | Ikona po lewej. Obraz w Base64 ma pierwszeństwo, a `tone` wybiera `accent`, `alert` lub `none` |
| `trailing_text`, `trailing_emoji`, `trailing_icon_b64`, `trailing_tone` | Tekst po prawej do 16 znaków, opcjonalna ikona i jej odcień |
| `page` | Domyślnie `true`. `false` daje kartę informacyjną. Kliknięcie nie wywoła akcji providera |
| `brief_tap` | Lista akcji po uruchomieniu strony, domyślnie `default`. `tap` jest aliasem dla Brief. `callback` wysyła `%kind=brief`, `%gesture=tap`. `callback+collapse` wysyła zdarzenie i zwija Brief |
| `page_header` | Domyślnie `true`. Tytuł i podtytuł karty wypełniają puste `exp_title` i `exp_body` na stronie |
| `page_height` | Wysokość startowa strony, 80–640 dp. Jeśli puste, używa `exp_height` albo domyślnie 240 dp z własną treścią i 96 dp bez niej |
| `on_shown`, `on_hidden` | Akcje wczytania i zwolnienia widoku. Callback wysyła osobne zdarzenia `shown` i `hidden`. Aktualizacja treści otwartej strony nie jest kolejnym kliknięciem |

Essentials rysuje wiersz karty i po kliknięciu otwiera stronę. Na tej stronie TaskerIslandIntegration rysuje przyciski, pole tekstowe i pozostałą treść. Akcja `brief_tap` wykonuje się po utworzeniu strony, więc przy automatycznym zwijaniu może być widoczna krótka animacja. Ponowne utworzenie powierzchni przez hosta może ponownie zgłosić `tap` i `shown`. Domyślna obsługa starszych kart z `on_shown` jest zachowana.

Dostarczona wersja Essentials wiąże standardowe `collapse` z kluczem elementu providera. Brief należy do Essentials, więc TaskerIslandIntegration wykorzystuje ścieżkę hosta, która zamyka Brief i wywołuje bezokienkowy punkt wejścia aplikacji. Ekran TaskerIslandIntegration pokaże się tylko po jawnej akcji `open_app` i włączeniu jej w ustawieniach. To zachowanie zależy od implementacji hosta.

**Przełącz światło i zwiń**

```text
json:{"kind":"brief","key":"swiatlo","title":"Światło","subtitle":"Dotknij, aby przełączyć","emoji":"💡","brief_tap":"callback+collapse","data":"toggle-light"}
```

**Otwórz stronę z przyciskami**

```text
json:{"kind":"brief","key":"zadania","title":"Zadania","exp_buttons":"Odśwież=refresh;Gotowe=done@collapse;Zwiń=@collapse"}
```

`Gotowe` wysyła `%gesture=button` i `%id=done`, po czym zwija wyspę. `Zwiń` jedynie zwija ją. Samo otwarcie strony może też odesłać zdarzenie po ustawieniu `brief_tap:callback`.

## Pola wspólne

| Pole | Działanie |
|---|---|
| `kind` | `item` domyślnie, `brief`, `attach` albo `option` |
| `key` | Do 40 znaków, domyślnie `default`. Ten sam klucz w obrębie rodzaju aktualizuje element. Prefiksy `brief.` i `attach.` są zarezerwowane dla powierzchni. Klucz opcji nie może zawierać `=` |
| `data` | Dołączane do zdarzeń jako `%data` |
| `merge` | `true` modyfikuje tylko podane pola. Puste pole w jawnie wysłanym JSON może wyczyścić wartość |
| `expire_s` | Czas do usunięcia w sekundach. Przy `merge` brak pola zachowuje termin, `0` go anuluje. `on_expire` obsługuje wygaśnięcie podczas pracy procesu lub po jego ponownym uruchomieniu |
| `token` | Wymagany w eksportowanych intencjach API. Użyj tokenu wygenerowanego w ustawieniach jako osobnego Extra albo pola głównego obiektu JSON. Tryb otwarty celowo zezwala na żądania bez tokenu |
| `action` | Gdy pole jest puste, dodaje lub aktualizuje konfigurację. Dostępne polecenia poniżej |

Maksymalnie 6 elementów, 4 karty, 1 dodatek i 12 opcji. Najnowszy wpis trafia na początek swojej listy.

W aktualizacji pojedynczej i w pakiecie `expanded:false` dla pigułki i `page:false` dla karty Brief
usuwają pola danego widoku, również te przesłane w tej samej aktualizacji.
Kreator sprawdza limit 64 wierszy w tablicach i w zapisie skróconym. Istniejące profile
z dłuższą listą w zapisie skróconym nadal wyświetlają pierwsze 64 wiersze.
Przy ukrytej linii aplikacja pomija automatyczne `peek`, nawet gdy `line_visible:false` pochodzi z poprzedniej aktualizacji.

## Polecenia z Taskera (`action`)

| Polecenie | Działanie |
|---|---|
| `remove` | Usuń `kind` i `key` |
| `clear` | Usuń cały `kind`. Przy pustym `kind` usuń wszystkie rodzaje |
| `expand` | Rozwiń własny `item` o kluczu `key`, jeśli ma widok. Essentials ogranicza żądania do jednego na 30 s |
| `peek` | Pokaż linię `item` o kluczu `key`. `peek_ms` wynosi 1000–8000 ms, domyślnie 5000. Wartość 0 używa czasu ustawionego w Essentials. Essentials ogranicza żądania do jednego na 10 s |
| `collapse`, `dismiss` | Zwiń własny element lub aktualnie otwartą stronę Brief o danym `key`. Sam dodatek pod odtwarzaczem może wykonywać callbacki oraz znikać przez `remove` |
| `keep_alive` | Odłóż automatyczne zwinięcie aktywnego widoku |
| `batch` | Zapisz i opublikuj razem wpisy z listy `entries` |
| `republish` | Przekaż jeszcze raz zapisany stan do Essentials |
| `open_app` | Otwórz TaskerIslandIntegration, jeśli ta opcja jest włączona w aplikacji |

### Aktualizacja kilku wpisów

Polecenie `batch` przyjmuje listę od 1 do 23 konfiguracji. Każdy wpis może mieć własne `kind`, `key`, `merge`, `expire_s` i dane. Jeśli pakiet zawiera błędny rodzaj lub klucz, żaden wpis nie zostanie zapisany. Token ustaw na zewnątrz listy. Polecenia usunięcia, otwarcia i podglądu wyślij osobno.

```text
json:{"action":"batch","entries":[{"key":"status","text":"Gotowe","merge":true},{"kind":"brief","key":"plan","title":"Plan dnia","subtitle":"2 zadania"}]}
```

## Gesty i akcje

`tap`, `long_press` i `on_open` elementu `item` działają wtedy, gdy Essentials deleguje dany gest. Domyślny `tap` rozwija element z widokiem, a element bez widoku wysyła `callback`. Długie przytrzymanie skonfigurowane w Essentials ma pierwszeństwo.

`expanded_tap` obsługuje dotknięcie tła strony, `input_action` wysłanie pola tekstowego. Domyślnie obie akcje wysyłają `callback`. Kliknięcie przycisku wykonuje własne akcje przycisku. `on_shown`, `on_hidden`, `on_timeout` i `on_expire` są opcjonalne.

`on_timeout` ustawia akcję po czasie widoku rozwiniętego elementu `item`. Obsługuje te same akcje co pozostałe gesty, np. `collapse`, `remove`, `callback` i ich kombinacje. Callback wysyła `%gesture=timeout`. Gdy pole `on_timeout` jest puste, widok po czasie się zwija. Puste `expanded_timeout_s` używa czasu ustawionego w Essentials, a `0` wyłącza timer dla tego elementu.

`dismissible:true` pozwala przesunąć rozwinięty element, aby go zamknąć. Opcjonalne `on_dismiss` ustawia akcję po tym geście; callback wysyła `%gesture=dismiss`, a `remove` usuwa element z zapisanych wpisów. Bez `remove` element pozostaje zapisany i może wrócić na wyspę.

Essentials obsługuje przesunięcia samodzielnie i przekazuje providerowi tapy jako pary zdarzeń DOWN/UP. Kreator pomija dawne pola `swipe` i `swipe_*` przy imporcie. Host zachowuje własne gesty, w tym zamknięcie elementu przy `dismissible:true`. Bieżący host również nie wykonuje flagi SDK `scrollable` ani żądań `sticky`. W długim widoku użyj `exp_pages`, aby użytkownik mógł przechodzić między stronami przyciskami.

| Akcja w liście | Działanie |
|---|---|
| `callback`, `tasker` | Wyślij zdarzenie bieżącego gestu |
| `ignore`, `none` | Pomiń akcję providera. Sam host nadal obsługuje własne pola i nawigację |
| `default` | Pozostaw domyślne zachowanie punktu wejścia, np. otwarcie strony Brief |
| `expand`, `expand:klucz` | Rozwiń bieżący własny element lub element o wskazanym kluczu. Pojedyncze `expand:brief` w akcji pigułki może otworzyć przegląd Brief, jeśli włączono go w Essentials |
| `collapse`, `dismiss`, `remove`, `peek`, `keep_alive`, `clear` | Polecenia jak powyżej. `remove` dotyczy bieżącego wpisu, `clear` wszystkich rodzajów |
| `open_app`, `open` | Otwórz TaskerIslandIntegration po zezwoleniu w ustawieniach. Przy wyłączonej opcji akcja gestu wysyła callback |

Łącz akcje przez `+`, np. `callback+collapse`. Akcje są wywoływane w podanej kolejności. Pojedyncze natywne akcje pigułki, takie jak `expand`, mogą wykonać się bez limitu żądań providera.

## Pigułka, linia i priorytet (`kind:item`)

| Pole | Działanie |
|---|---|
| `text`, `text2`, `emoji`, `icon_b64` | Dwa miejsca na tekst do 32 znaków lub ikonę. Kolejność to ikona, `text`, `text2`. Przy pustej pigułce wyświetla się kropka |
| `compact_cells` | Opcjonalna lista JSON z 1–2 komórkami. Każda przyjmuje `key`, `text`, `emoji`, `icon_b64`, `tone` i `solo_only`. Można połączyć ikonę i tekst w tej samej komórce. Poprawna lista zastępuje zwykły układ pigułki |
| `tone`, `text_tone`, `text2_tone`, `icon_tone`, `line_tone` | `accent`, `alert`, `none`. `none` zachowuje kolory ikony. `line_tone` dotyczy ikony linii. SDK przyjmuje `text_tone` i `text2_tone`, a tekst w aktualnym Essentials używa kolorów hosta |
| `solo_only`, `text2_solo_only`, `icon_solo_only` | Pokazuj pole tylko wtedy, gdy może wyświetlić się samodzielnie |
| `compact_visible` | `false` ukrywa pigułkę. Element może nadal wyświetlić linię lub widok rozwinięty |
| `placement`, `priority`, `priority_override` | `dynamic` lub `pinned`. Priorytet domyślnie 30. Niższa wartość daje wyższy priorytet. Kolejność użytkownika ma pierwszeństwo przed `priority`, a `priority_override` może dać chwilowe pierwszeństwo |
| `line_visible`, `line_start`, `line_end`, `line_emoji`, `line_icon_b64` | `line_visible:false` wyłącza publikowanie własnego tekstu linii. Linia dziedziczy tekst z `text` i ikonę z pigułki, jeśli nie ustawiono własnych. Maks. 120 znaków na tekst |
| `peek`, `peek_ms`, `expand` | Automatyczne żądanie po wysłaniu konfiguracji. Przy `expand:true` żądanie peek jest pomijane. Expand wymaga widoku |
| `dismissible` | Pozwala Essentials zamknąć element gestem. `on_dismiss` ustawia akcję po zamknięciu, np. `callback+remove` |
| `expanded` | `true` włącza pusty widok. Ustawienie pola `exp_*` również włącza widok |
| `expanded_timeout_s`, `on_timeout` | Czas widoku rozwiniętego w sekundach (1–86400) i akcja po jego upływie. Puste pole czasu używa ustawienia Essentials; `0` wyłącza timer. Pusta akcja zwija widok. |

Przykład pigułki, w której pierwsza komórka łączy ikonę i tytuł, a druga pokazuje licznik.

```text
json:{"key":"music","compact_cells":[{"key":"track","emoji":"🎵","text":"Muzyka","tone":"none"},{"key":"count","text":"2/3"}]}
```

## Treść i przyciski (element, strona Brief lub dodatek)

| Pole | Działanie |
|---|---|
| `exp_title`, `exp_body`, `exp_emoji`, `exp_image_b64` | Tytuł, opis, duże emoji lub obraz w Base64 |
| `exp_progress`, `exp_progress_label` | Postęp 0–100 i opcjonalny podpis |
| `exp_rows` | Do 64 wierszy w formacie `Etykieta=Wartość;…` albo na liście `[{"label":"Wiatr","value":"12 km/h; porywy"}]` |
| `exp_input`, `exp_input_button`, `input_action`, `input_clear` | Podpowiedź w polu, etykieta przycisku (domyślnie OK), lista akcji i zachowanie pola po wysłaniu. `input_clear:false` zachowuje wpis. Przycisk widoku i Gotowe na klawiaturze wysyłają te same dane. Callback zwraca `input` i wpisany `%value` |
| `exp_pages`, `on_page` | Od 1 do 8 stron ze zmienną treścią. `on_page:callback` wysyła `page` i numer strony od 1 po naciśnięciu przycisku nawigacji |
| `exp_buttons`, `exp_button_columns` | Maks. 4 przyciski. Domyślnie 2 w wierszu w Brief, w innych widokach maks. 4 |
| `exp_height` | Wysokość startowa 80–640 dp (dodatek 40–240 dp) |
| `exp_bg`, `exp_text_color`, `accent` | Kolory tła, tekstu i akcentu, np. `#101820`. Tło przyjmuje też `transparent` lub `host`. Wartość `host` odsłania tło Essentials. Przy braku własnego koloru tekstu aplikacja dobiera go do tła. Akcent określa tło przycisków, a kolor ich napisów dobierany jest automatycznie dla kontrastu. Podgląd korzysta z akcentu Essentials, gdy aplikacje są połączone |

Krótki zapis przycisków `Etykieta=id@akcja1@akcja2` dodaje callback automatycznie, jeśli podasz `id`. Wartość `@collapse` wykonuje samą akcję. Pełny zapis pozwala ustawić id, wartość i listę akcji niezależnie.

```text
json:{"kind":"brief","key":"tryb","title":"Tryb","exp_buttons":[{"label":"Włącz","id":"mode","value":"on","actions":"callback+collapse"},{"label":"Zwiń","actions":"collapse"}]}
```

Wpisy w `exp_pages` mogą przesłaniać `exp_title`, `exp_body`, `exp_emoji`, `exp_image_b64`, `exp_progress`, `exp_progress_label` i `exp_rows`. Przyciski, pole tekstowe i kolory są wspólne dla wszystkich stron.

```text
json:{"kind":"brief","key":"plan","title":"Plan dnia","exp_pages":[{"exp_title":"Rano","exp_body":"Przygotuj zadania"},{"exp_title":"Po południu","exp_body":"Sprawdź postępy"}],"on_page":"callback"}
```

## Dodatek i opcje

`kind:attach` pokazuje powierzchnię pod rozwiniętym odtwarzaczem, jeśli Essentials ma włączone dodatki. `match_title` określa tytuł utworu. Puste pole działa, gdy żadna aplikacja nie zgłosi dopasowanego dodatku. `exp_height` domyślnie 72 dp. `beat_ms` ustawia rytm poświaty 250–2000 ms, `beat_offset_ms` przesunięcie, a `moving_lights:false` wyłącza ruch poświaty. Jeden nowy dodatek zastępuje poprzedni.

`kind:option` tworzy przełącznik w opcjach providera w Essentials. `title` (do 48 znaków) dziedziczy `text` lub `key`. `checked` domyślnie `false`. Przełączenie wysyła `%gesture=option`, `%id` równy kluczowi i wartość `%value`. Stan pozostaje zapisany.

## Zgodność z Island SDK Provider

Rozpoznawanie opiera się na pakiecie i bieżącym certyfikacie podpisu. Porównano wydania
[oryginału](https://github.com/sameerasw/essentials/releases/tag/v22.1-beta.3) oraz
[forka Nes0x](https://github.com/Nes0x/essentials/releases/tag/fork-v22.1-beta.3-build.22).
Oba mają kod 76. Numer SDK nie rozróżnia ich rozszerzeń.

| Funkcja | Warunek |
|---|---|
| Pigułki, Brief i przełączniki | Aktywne połączenie z obsługującym je hostem i zgoda użytkownika |
| Dodatek audio | Host zgłasza `supportsAttachments` w czasie połączenia |
| `expanded_timeout_s`, `on_timeout`, `on_dismiss` | Podpis Nes0x i kod wersji od 76. To założenie zgodności kolejnych wydań, ponieważ SDK nie negocjuje osobno tych pól |
| `dismissible`, `expire_s`, `on_expire` | Niezależne od trzech rozszerzeń forka |

Dla starszych i nierozpoznanych wersji kreator ukrywa trzy pola rozszerzeń.
Podczas wysyłania do hosta są one pomijane także dla poleceń spoza kreatora i wpisów pakietu.
Aplikacja nie zmienia oryginalnego profilu w Taskerze. Po zmianie podpisu hosta ponownie zatwierdź dostęp.


Porównanie dotyczy kontraktu SDK i implementacji hosta z Essentials `f36b8da`, przypiętej w kompilacji TaskerIslandIntegration.

| Obszar | Obsługa w TaskerIslandIntegration |
|---|---|
| Odkrywanie providera i parowanie | Manifest zawiera nazwę, opis, priorytet i ekran ustawień. SDK weryfikuje zapisany certyfikat hosta. **Dostęp Essentials do Wyspy** pokazuje zapisany odcisk i pozwala cofnąć zgodę |
| Dane SDK | Pigułka z 1–2 komórkami, linia, widok rozwinięty, karty Brief, przełączniki i jeden dodatek pod odtwarzaczem. Ponowne połączenie odtwarza zapisane wpisy |
| Powierzchnie | Przekazywanie rozmiaru, migawki do animacji, akcent, odstępy i miejsce na kamerę z Essentials. Przekazywanie żądania fokusu przy polu tekstowym oraz podtrzymywanie widoku przy dotknięciu |
| Żądania hosta | Podgląd, rozwinięcie, zwinięcie, zamknięcie, ponowne przeliczenie rozmiaru, podtrzymanie, klawiatura i jawne otwarcie aplikacji. Essentials decyduje o limitach i obsłudze żądań |
| Ograniczenia hosta | Essentials zachowuje gesty przesuwania, kolor tekstu pigułki, priorytet użytkownika i ustawienia dodatków. Ignoruje `sticky` i `scrollable`. Dodatek audio nie ma własnego zakresu hosta dla klawiatury i podtrzymania ekranu. Bieżący host nie przekazuje zmiany jasnego i ciemnego motywu w `HostInfo` |
| Rozszerzenia dla Taskera | Zdarzenia gestów, stron i cyklu życia, aktualizacje częściowe i grupowe, terminy wygaśnięcia, kreator z podglądem i szablony |

[Dokumentacja SDK](https://github.com/Nes0x/essentials/blob/f36b8da97bd64a51fd5eada2ac8f703ecb0eebc6/docs/ISLAND_PROVIDERS.md) · [Implementacja hosta](https://github.com/Nes0x/essentials/tree/f36b8da97bd64a51fd5eada2ac8f703ecb0eebc6/app/src/main/java/com/sameerasw/essentials/island/remote)

## Wtyczka Taskera 1.3

Użyj **Akcja wyspy (zalecana)**, aby utworzyć lub zmienić pigułkę, kartę Brief, dodatek audio lub przełącznik albo wybrać Polecenie i sterować istniejącymi wpisami. **Pobierz informacje (zalecane)** umożliwia sprawdzenie instalacji, połączenia, wersji, forka, aktywności wpisu lub listy aktywnych kluczy. **Własny JSON** i cztery stany profili pozostają osobno.

W **Profil → Zdarzenie → Plugin → TaskerIslandIntegration → Zdarzenie wyspy (zalecane)** wybierz rodzaj zdarzenia. Rodzaj elementu, klucz i identyfikator to opcjonalne filtry dokładnego dopasowania; puste pole pasuje do każdej wartości. Możesz nasłuchiwać jednego rodzaju zdarzenia lub wszystkich przekazanych zdarzeń. Dostarczenie zdarzenia zależy od konfiguracji akcji i możliwości Essentials.

| Zdarzenie w Taskerze | Wartość gestu | Znaczenie |
| --- | --- | --- |
| Dowolne zdarzenie | — | Każde przekazane zdarzenie pasujące do filtrów. |
| Dotknięcie elementu | `tap` | Przekazane dotknięcie; ustaw wysłanie zdarzenia. |
| Przytrzymanie elementu | `long` | Przekazane przytrzymanie; reakcja hosta może mieć pierwszeństwo. |
| Dotknięcie tła widoku | `expanded_tap` | Dotknięcie tła własnej treści. |
| Polecenie otwarcia z Essentials | `open` | Przekazane polecenie otwarcia, nie pojawienie się widoku. |
| Naciśnięcie przycisku | `button` | Przycisk przekazuje identyfikator i ustawioną wartość. |
| Zatwierdzenie tekstu | `input` | Zatwierdzony tekst trafia do wartości zdarzenia. |
| Zmiana strony | `page` | Przejście na stronę; wartość to numer strony od 1. |
| Zmiana przełącznika | `option` | Zmienił się stan przełącznika. |
| Pojawienie się widoku | `shown` | Utworzono widok; zdarzenie może się powtórzyć. |
| Zniknięcie widoku | `hidden` | Zamknięto widok; wpis nie musi zostać usunięty. |
| Zamknięcie gestem | `dismiss` | Zamknięcie gestem na zgodnym forku; wpis może pozostać zapisany. |
| Upłynął czas wyświetlania | `timeout` | Upłynął timer rozwinięcia na zgodnym forku; wpis może pozostać zapisany. |
| Upłynął czas ważności elementu | `expire` | Upłynął czas ważności wpisu i został on usunięty. |

### Aktualizacja istniejących profili

1. Wykonaj kopię profili Taskera przed instalacją aktualizacji na istniejącej aplikacji.
2. Zachowaj działające akcje, zapytania i zdarzenia. Nazwy komponentów Androida, zapisane konfiguracje i zmienne wynikowe zostały zachowane. Starsze bloki mają dopiski i wskazują zalecane odpowiedniki.
3. Jeśli chcesz przejść na nowe bloki, zrób kopię zadania lub profilu, przenieś ustawienia elementu albo filtry i przetestuj przed wyłączeniem starego bloku. Nie pozostawiaj obu pasujących profili aktywnych, chyba że oba zadania mają się uruchamiać.
4. Istniejący profil Dowolne zdarzenie wyspy staje się Zdarzeniem wyspy bez filtra rodzaju zdarzenia, dopóki sam go nie wybierzesz. Starsze bloki Dotknięcie pigułki i Przytrzymanie pigułki pasują wyłącznie do pigułek; aby odtworzyć to zachowanie w nowym bloku, ustaw rodzaj Pigułka.
5. W nowej akcji zapytania wybierz typ zapytania przed użyciem zmiennej wynikowej. Zdarzenie wyspy zwraca te same sześć zmiennych: %ti_kind, %ti_key, %ti_gesture, %ti_id, %ti_value i %ti_data. Zobacz [zmienne Taskera](README.pl.md#wtyczka-taskera).

Przetłumaczone nazwy akcji i zdarzeń nie zmieniają kluczy i wartości JSON ani kontraktu Send Intent i callbacków. W kreatorze Wyślij zdarzenie odpowiada wartości callback; widoczny widok nie jest tym samym co zapisany aktywny wpis.

## Interaktywny kreator

W **Podstawach** zacznij od szablonu, wybierz rodzaj, wpisz unikalny klucz i główną treść.
**Więcej sposobów rozpoczęcia** zawiera bibliotekę i import JSON. Zalecana **Akcja wyspy** i samodzielny kreator pozwalają wybrać rodzaj lub polecenie. Starsze dedykowane bloki zachowują swój ustalony wybór. **Opcje** grupują wygląd, interakcje i czas życia.
Polecenia prowadzą od razu do **Eksportu**. Dotknij dowolnego etapu na pasku kroków,
aby od razu do niego przejść, lub użyj przycisków **Wstecz** i **Dalej**. Systemowy przycisk lub gest Wstecz także wraca do poprzedniego etapu (polecenia pomijają Opcje). Dopiero w Podstawach wraca do wyspy albo opuszcza edytor Taskera. Dane formularza
pozostają zapisane, a eksport i test nadal wymagają poprawnych pól. Wybór rodzaju pokazuje
ikonę i objaśnienie. Nazwy pól i wartości są tłumaczone; oryginalne klucze i wartości API
pozostają w JSON. Przybliżony podgląd jest dostępny pod
formularzem. Ekran eksportu pokazuje końcowy podgląd, uwagi, zdarzenia Taskera i JSON.
Wysłanie testu po potwierdzeniu naprawdę zmienia wpisy, także przez zastąpienie, wyparcie
lub usunięcie. Do testów używaj osobnych kluczy. Testy ze zmiennymi uruchamiaj w Taskerze.

**Biblioteka** przechowuje niezależne lokalne kopie aktywnej konfiguracji. Wpisz nazwę i wybierz
**Zapisz jako nowy**. Aby zmienić projekt, otwórz go, wprowadź zmiany i wybierz **Aktualizuj**.
Pole nazwy służy też do operacji **Zmień nazwę**. Możesz wyszukiwać, filtrować według rodzaju,
duplikować lub potwierdzić usunięcie. Sekcja **Zapisane na wyspie** odczytuje lokalne wpisy
providera bez wewnętrznego terminu wygaśnięcia. Przed wysłaniem ustaw nowy czas życia.
Operacje biblioteki niczego nie publikują. Zapis akcji w Taskerze tworzy niezależną kopię.

**Importuj JSON** otwiera bieżącą konfigurację jako tekst. Wklej dane, otwórz plik UTF-8,
skopiuj JSON lub Extra dla Send Intent albo zapisz dokument. Import zatwierdza tekst.
Przejrzyj nieznane pola i anuluj, popraw tekst albo potwierdź pominięcie pól.
Eksport kreatora i biblioteka pomijają token. Send Intent wymaga podania go osobno,
a akcje wtyczki dołączają aktualny token automatycznie.

* Pigułka mieści dwie komórki. Ikona Base64 ma pierwszeństwo przed emoji. Własne komórki
  zastępują standardowe. Linia może odziedziczyć standardowy tekst i ikonę. Ukrycie linii
  wyłącza peek. Rozwinięcie ma pierwszeństwo przed peek. Host ogranicza priorytet do 11–100.
  Priorytet wymuszony wyprzedza kolejność użytkownika.
* Treść może włączyć rozwinięcie. Jawne wyłączenie pomija pola widoku. W trybie merge
  usuwa też poprzednie pola widoku. Zwykle pominięte pola zachowują wartość.
  Jawne puste ciągi można podać w edytorze tekstowym.
* Strona Brief jest domyślnie aktywna. Wyłączenie usuwa interakcje strony. Aby korzystać
  z przycisków, unikaj zwijania, zamykania i usuwania karty przy dotknięciu.
  Wysłanie tekstu wymaga pola wejściowego. Akcja zmiany strony wymaga kilku stron,
  z wyjątkiem aktualizacji warunkowych lub częściowych.
* Oryginalny i nierozpoznany host domyślnie pomijają rozszerzenia timera i zamknięcia gestem.
  Wybierz **Projekt dla Nes0x**, aby przygotować konfigurację przenośną. Publikacja sprawdza
  rzeczywistego hosta. Test audio wymaga potwierdzonej obsługi. Przełącznik nie ma rozwinięcia.

Dla flag i list wyboru użyj przycisku %. W pola liczbowe i tekstowe wpisuj zmienne bezpośrednio.
Nowe akcje wtyczki sprawdzają wartości dynamiczne przy wykonaniu. Zmienna zastępująca całą
listę musi zwrócić poprawny JSON. Starsze akcje zachowują dotychczasowe kodowanie pakietu.

```text
json:{"key":"job","text":"%BATT%","expanded":true,"exp_progress":"%progress","exp_body":"%text","expanded_timeout_s":0}
json:{"kind":"brief","key":"plan","title":"%TIME%","page":true,"exp_buttons":[{"label":"OK","id":"ok","actions":"callback+collapse"}]}
```
