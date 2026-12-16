# Utrzymanie Tasker Island Integration

[English](DEVELOPMENT_GUIDE.md) · **Polski**

[Instalacja SDK i kompilacja](../README.pl.md#kompilacja) · [Format poleceń](../DOCS.pl.md)

## Mapa zmian

Źródła i testy są w pakiecie `pl.nes0x.taskerislandintergration` w katalogach `app/src/main/java` i `app/src/test/java`.

Katalogi grupują kod według funkcji. Zachowaj nazwy klas z manifestu i profili Taskera. Testy umieszczaj w odpowiadającym katalogu pod `src/test`.

| Katalog | Odpowiedzialność | Testy |
|---|---|---|
| `tasker/` | Protokół wtyczki, edytory, SEND i TAPPED | PluginProtocolTest, PluginEditorTest |
| `island/` | Polecenia, stan, gesty i koordynacja przez IslandBridge | IslandEntriesTest, BriefConfigurationTest |
| `host/` | Sesja Binder, usługa Essentials i format SDK | EssentialsHostTest, BriefInteractionTest |
| `builder/` | Formularz, reguły, edytory pól i podgląd | BuilderRulesTest, BuilderMatrixTest, BuilderUiTest |
| `storage/` | Ustawienia, biblioteka i odtwarzanie formularza | BuilderIntegrationTest, BriefInteractionTest |
| `surface/` | Widoki zdalne, przyciski i obrazy | ButtonContrastTest, BriefInteractionTest |
| `updates/` | Stabilne wydania GitHub, ustawienia i powiadomienia | StableReleaseTest, UpdateNotificationsTest |
| `ui/` | Ekran główny i język | MaterialUiTest, EnglishUiTest |

Na urządzeniu zatwierdź dostęp w Essentials. Wyślij z kreatora szablon Brief z przyciskami.
Sprawdź odbiór TAPPED w Taskerze, w tym identyfikator przycisku i wartość. Powtórz po aktualizacji
bez odinstalowania aplikacji. Sprawdź też cofnięcie dostępu i zachowanie po wygaśnięciu wpisu.

## Kontrakty Taskera i kreatora w 1.3.0

TaskerBlock definiuje stabilne aktywności edytorów; IslandAction korzysta z kreatora ze swobodnym wyborem rodzaju, a IslandQuery używa IslandQueryType. AnyEvent zachowuje tożsamość aktywności i dodaje opcjonalny event_filter. PluginProtocol stosuje ten filtr wyłącznie w AnyEvent, a następnie filtry rodzaju, klucza i identyfikatora. Zachowaj ograniczenie starszych zdarzeń dotknięcia i przytrzymania do pigułek oraz konfiguracje AnyEvent bez filtra. PluginIcons i BuilderPresentation udostępniają ikony i tłumaczenia wyłącznie do prezentacji; nie zapisuj etykiet w JSON ani pakietach. AppAppearance dostarcza wspólną kolorystykę aplikacji i wtyczki, niezależną od treści wyspy.

Przy zmianach sprawdzaj nowe i starsze konfiguracje w PluginProtocolTest oraz nawigację etapów i etykiety w BuilderUiTest, MaterialUiTest i EnglishUiTest. Zachowaj publiczny kontrakt i ścieżki manifestu.

PendingEvents przechowuje w pamięci do 128 zdarzeń przez 60 sekund, aby kilka profili
mogło odpytać o to samo zdarzenie. Obsługuj zdarzenia i ich wygaśnięcie na głównym wątku.
Powiąż opóźnione żądania z bieżącym połączeniem Binder. Przed automatycznym pokazaniem linii
lub rozwinięciem sprawdź, czy wpis nie został zastąpiony.

## Aktualizacja SDK

Porównaj moduły island-sdk i island-sdk-compose ze wskazaną w README rewizją.
Sprawdź Compose BOM, AGP i Kotlin po synchronizacji. Zmień przypięty SHA w obu plikach README i workflow
w jednym commicie. Przetestuj istniejący profil Taskera na poprzednim i nowym hoście.

## Automatyzacja

Scalaj zmiany kodu przez commit scalający. CI przechowuje niepodpisany APK przez siedem dni. Ręczne uruchomienie na main sprawdza drugiego rodzica commitu. Wykorzystuje APK z PR w tym samym repozytorium tylko przy zgodności drzewa Git i ustawień wersji, dostępności pliku oraz po udanych testach jednostkowych i teście emulatora Androida 14. Wydanie zachowuje numer pierwotnej kompilacji. Brak pliku, jego wygaśnięcie lub bezpośrednia zmiana na main wymagają nowej kompilacji i testów. Niezgodność sumy kontrolnej zatrzymuje podpisywanie. Źródła i opis wydania zawsze pochodzą z main. PR dotyczący tylko konfiguracji procesu wydawania przechodzi kontrole konfiguracji bez kompilacji Androida.

Kontrola projektu sprawdza manifest, akcje i dokumentację. Testy Debug działają równolegle z kompilacją niepodpisanego wariantu Release. Na PR ze zmianami kodu oraz przy braku zgodnego APK zadanie Debug buduje także APK dla emulatora. Podpisanie wymaga sukcesu kompilacji Release oraz testu na emulatorze. Podpisywanie tylko po ręcznym uruchomieniu na main
uruchamia się w chronionym środowisku `android-release`. Ustaw wymaganych recenzentów,
ogranicz gałęzie wdrożeniowe do `main` i dodaj zmienną środowiska
`ANDROID_RELEASE_CERT_SHA256` z odciskiem SHA-256 istniejącego certyfikatu podpisującego.
Workflow podpisuje APK przy dostępności dotychczasowego klucza, hasła, zgodnego odcisku i po zaliczeniu emulatora. Domyślny tryb build nie publikuje; jawne tryby wydania najpierw tworzą i weryfikują szkic. Zobacz [zasady wydawania](RELEASING.md). Wydanie zawiera pakiet źródeł oraz odnośniki do kodu i informacji licencyjnych.
Opis wydania zawiera do 12 ostatnich zmian oraz porównanie z poprzednim tagiem wersji.

Przed ręczną publikacją sprawdź przebiegi dla commitu.

```sh
gh run list --commit "$(git rev-parse HEAD)"
```

Ponów błędne zadanie zamiast tworzyć drugie wydanie. Przy aktualizacji zachowaj klucz
i przygotuj wyższe wartości releaseCode oraz versionName w app/build.gradle.kts w PR z funkcją. Aktualizator porównuje nazwy stabilnych wersji.

## Reguły i weryfikacja kreatora

BuilderSchema określa typy i grupy. BuilderState przechowuje stan roboczy. BuilderRules.active
steruje widocznością i obecnością pola w wyniku. BuilderRules.errors blokuje zapis.
BuilderState.warnings podaje uwagi. BuilderJson sprawdza kopię przed importem. BuilderLibrary
używa oddzielnego prywatnego pliku preferencji. BuilderRecovery przechowuje obrazy poza pakietem
stanu aktywności. TaskerFields oddziela zmienne od struktury JSON w wersjonowanych pakietach.
PluginProtocol sprawdza wynik po podstawieniu. Rozszerzając schemat, zachowaj testy starych pakietów.

Porównaj bieżącą i proponowaną rewizję SDK według config/essentials-sdk.toml, zwłaszcza RemoteItemMapper, PayloadValidator i IslandPayload. Uruchom lokalnie lekki walidator projektu. Stosuj [AGENTS.md](../AGENTS.md) dla testów ukierunkowanych i końcowego CI PR. Przed scaleniem zapewnij pokrycie testami debug, kompilacją i właściwym lint; brakujące kontrole wykonaj lokalnie lub w CI build-only, bez dublowania. BuilderRulesTest
sprawdza zależności, a BuilderMatrixTest pary rodzaju i pola dla różnych hostów.
BuilderIntegrationTest sprawdza zapis i Taskera. BuilderUiTest obejmuje edytor z ustalonym
rodzajem, schowek i obsługę stron na małym ekranie. BriefInteractionTest używa obu dróg
wysyłania, testowego hosta Binder i sprawdza zmienne profilu. Robolectric używa API 34.

### Macierz testów na urządzeniu

Powtórz dla aplikacji i odpowiadających bloków. Sprawdź oryginał, rozpoznany fork Nes0x
z kodem 76+, nieznany podpis i brak połączenia. Do poleceń i wygasania używaj środowiska testowego.

| Zakres | Procedura i oczekiwany wynik |
|---|---|
| Wszystkie pola | Przejdź GROUPS dla każdego rodzaju. Sprawdź brak, wartość jawną, pustą, dynamiczną, błędną i graniczną. Porównaj aktywne pola z JSON i obiektem SDK. |
| Pigułka | Połącz ikonę, dwa teksty, własne komórki, ukrytą linię, peek, rozwinięcie i zerowy timer. Sprawdź dwie komórki i kolejność zdarzeń. |
| Brief | Przełącz stronę i nagłówek, przestaw strony i przyciski, wyślij tekst i sprawdź ID, dane oraz wartość zdarzenia. |
| Audio i opcja | Zmień utwór, obsługę hosta i stan opcji. Sprawdź pojedynczy dodatek i zdarzenie przełącznika. |
| Polecenia | Sprawdź każdą akcję, pusty cel clear, odrzucenie błędnego pakietu, merge i wygasanie. |
| Wymiana danych | Kopiuj, wklejaj i otwieraj pliki w obu kierunkach. Sprawdź Unicode, cudzysłowy, duże obrazy, obce pola, błędny blok, anulowanie i ponowny zapis. |
| UI | Powtórz po polsku i angielsku, w obu motywach, na małym ekranie, z klawiaturą i TalkBack, po obrocie i odtworzeniu procesu. |
| Aktualizacja | Zainstaluj na poprzedniej wersji z tym samym podpisem. Uruchom stare profile, zmień kopię i potwierdź niezależność starej akcji. |

Uruchamiaj scripts/test_emulator.sh tylko na jednorazowym emulatorze z APK debug.
Sprawdź TAPPED i profile wtyczki na urządzeniu z Taskerem. Opisz wyniki osobno od testów JVM.

## Stan i wydajność

Przechowuj indeksy pól tylko do odczytu w ModeSchema osobno dla każdego języka.
Widoczność i poprawność pól ustalaj w BuilderRules na podstawie bieżącego formularza.
Nie przechowuj w schemacie formularzy roboczych, tokenów ani obrazów użytkownika.

Logikę zmian wpisów trzymaj w IslandEntries. Do funkcji publication przekaż czas i funkcję
odczytu. IslandBridge zapisuje zmienione grupy razem, planuje następne wygaśnięcie,
publikuje stan w hoście i wysyła zdarzenia w ustalonej kolejności. Zachowuj tożsamość
aktywnych wpisów dla opóźnionych żądań peek i expand. Testuj dokładny moment wygaśnięcia,
ponowną publikację i jednoczesne zmiany w różnych grupach.

## Nazewnictwo

Stosuj konwencje Kotlina i pełne nazwy opisujące przeznaczenie kodu. Typom nadawaj
nazwy rzeczownikowe (`IslandConfiguration`, `BuilderRow`), operacjom czasownikowe
(`setField`, `buildConfiguration`), a parametrom nazwy opisujące ich rolę
(`fieldName`, `fieldValue`, `builderState`). W nazwach czasu trwania i wymiarów podawaj
jednostki. Zachowuj standardowe nazwy formatów, takie jak JSON. Nie zmieniaj nazw
komponentów Androida, metod wymaganych przez SDK, zmiennych Taskera, kluczy JSON ani kluczy ustawień.

CI najpierw używa standardowego adresu Maven Central, aby zachować tożsamość cache Gradle. Przy rozpoznanym przejściowym błędzie zależności `scripts/ci_gradle.py` przełącza na udokumentowane lustro Maven Central w Google Cloud, także dla pobrań Robolectric, a potem wykonuje ostatnią próbę pod pierwotnym adresem. Kompilacje Release i Debug korzystają z tej samej polityki. Cache wewnętrznych PR jest ograniczony do ich gałęzi scalania; zewnętrzne forki mają tylko odczyt. Rzeczywiste błędy kompilacji i testów nie są ponawiane. Zaplanowana kontrola kompatybilności uzupełnia cache głównej gałęzi bez publikowania.
