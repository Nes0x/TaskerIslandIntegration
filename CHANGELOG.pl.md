# Lista zmian

**Polski** · [English](CHANGELOG.md)

## 1.3.0

### Tasker
- Dodano Akcję wyspy do tworzenia i aktualizacji elementów oraz poleceń, a także Pobierz informacje z sześcioma zapytaniami.
- Rozszerzono dotychczasowe Dowolne zdarzenie wyspy do Zdarzenia wyspy z wyborem rodzaju, w tym dotknięcia tła i polecenia otwarcia. Zachowano działanie starych profili bez filtra.
- Oznaczono starsze bloki tworzenia, poleceń, zapytań i zdarzeń bez usuwania ich komponentów ani zmiany zapisanych konfiguracji. Własny JSON i stany pozostają osobno.
- Dodano ikony bloków Taskera, elementów, zdarzeń i zapytań.

### Aplikacja i kreator
- Wprowadzono wspólną zieloną kolorystykę aplikacji i edytorów Taskera, domyślnie ciemną, z motywem jasnym i systemowym.
- Rozdzielono Wyspę, Kreator i Ustawienia oraz uporządkowano kategorie ustawień.
- Dodano objaśnienia elementów i przetłumaczono nazwy pól, wartości i akcji, pozostawiając niezmienione wartości JSON.
- Umożliwiono przechodzenie przez kliknięcie etapu i cofanie systemowym Wstecz do poprzedniego dostępnego etapu, z zachowaniem formularza.

### Kompatybilność i utrzymanie
- Rozszerzono testy regresji protokołu i interfejsu, w tym starszych zdarzeń i nowych filtrów.
- Usprawniono pobieranie zależności w CI i kontrole emulatora.

[Zmiany od 1.2.0](https://github.com/Nes0x/TaskerIslandIntegration/compare/v1.2.0...befe3b6593b722792ee0f167a603c3596e9b2d90) · [Przewodnik aktualizacji profili](DOCS.pl.md#wtyczka-taskera-13)

## 1.2.0
- Uproszczono obsługę kreatora oraz zaktualizowano sprawdzone zależności i przypiętą rewizję SDK Essentials.
- Ograniczono niepotrzebne zapisy niezmienionych elementów wyspy.
- Ujednolicono konfigurację repozytorium i wykorzystano zweryfikowane kompilacje CI, gdy spełniają warunki wydania.

## 1.1.0
- Dodano sprawdzanie stabilnych wydań, opcjonalne codzienne powiadomienia o aktualizacjach i ikonę projektu.

## 1.0.1
- Uporządkowano nazwy Kotlin, kod i testy według funkcji.
- Oddzielono sesje Binder od obsługi poleceń, współdzielono formularz, walidację i podgląd.
- Zoptymalizowano indeksy pól, wygasanie wpisów i aktualizacje elementów.
- Ujednolicono CI i tryby wydawania oraz dodano sprawdzanie zgodności z aktualnym Essentials.

## 1.0
- Pierwsze publiczne wydanie z kreatorem, biblioteką, wtyczką Taskera i wymianą JSON.

Dokładne opublikowane pliki: https://github.com/Nes0x/TaskerIslandIntegration/releases
