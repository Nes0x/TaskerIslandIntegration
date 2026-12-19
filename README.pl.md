# Tasker Island Integration

[English](README.md) · **Polski**

Pokaż poziom baterii z Taskera obok aparatu albo dodaj kilka przycisków na karcie Brief. Każdy przycisk może uruchamiać inne zadanie w Taskerze.

Essentials wyświetla wyspę. W Taskerze ustawiasz, co ma się na niej pojawić i co ma się stać po dotknięciu. Ten dodatek łączy obie aplikacje.

[Strona projektu i przykłady](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=pl#demo) · [Pełna dokumentacja (EN)](DOCS.md)

## Co nowego w 1.5.0?

Łatwiej się odnaleźć w aplikacji i w edytorze Taskera. Podobne opcje są teraz razem, szablony mają własne kategorie, a przed dodaniem elementu możesz sprawdzić, jak będzie wyglądał.

- Sprawdź wygląd na przykładowych danych albo wybierz **Wyślij mimo to**, żeby zobaczyć na wyspie sam zapis zmiennych.
- Zacznij od gotowego przykładu. Szablony baterii i ładowania mogą też zapisać profil do importu w Taskerze.
- Wyszukuj ikony Material również w nagłówkach rozwiniętego widoku. Wybieraj własne kolory w motywie i w polach, które to umożliwiają.
- Dodatek jest dostosowany do Essentials 23.0, w tym do szerokich i kwadratowych kart w Podsumowaniu.

### Aktualizacja z wersji starszej niż 1.4.1

**Jeśli używasz starszych bloków Taskera, zrób kopię profili i [wymień te bloki przed aktualizacją](DOCS.md#updating-existing-profiles).** Po aktualizacji starych bloków nie da się uruchomić ani edytować. Jeśli korzystasz już z nowych bloków wtyczki, nie musisz ich wymieniać.

Jeśli samodzielnie ustawiłeś **Send Intent** lub **Intent Received**, [popraw nazwy akcji SEND i TAPPED](DOCS.md#send-and-receive), jeśli nadal używasz starej pisowni. Zmień tylko pole **Action**. Zostaw **Package**, **Class**, dodatkowe pola i token bez zmian. Nie udostępniaj tokenu.

<details>
<summary>Dokładne wartości dla ręcznych intentów</summary>

| Stara akcja | Nowa akcja |
| --- | --- |
| `pl.nes0x.taskerislandintergration.SEND` | `pl.nes0x.taskerislandintegration.SEND` |
| `pl.nes0x.taskerislandintergration.TAPPED` | `pl.nes0x.taskerislandintegration.TAPPED` |

W polu **Package** zostaw `pl.nes0x.taskerislandintergration`. W Send Intent w polu **Class** zostaw `pl.nes0x.taskerislandintergration.SendReceiver`.

</details>

<details>
<summary>Menu wtyczki w Taskerze</summary>

<table>
  <tr>
    <th>Akcje</th>
    <th>Zdarzenia</th>
    <th>Stany</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/tasker-actions.png" alt="Akcje" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/tasker-events.png" alt="Zdarzenia" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/tasker-states.png" alt="Stany" width="220"></td>
  </tr>
</table>

</details>

## Wymagania i instalacja

Potrzebujesz Androida 11 lub nowszego i wersji Essentials, która obsługuje aplikacje wyspy. Do przykładu poniżej potrzebujesz też Taskera.

1. [Pobierz APK](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest) i zainstaluj aplikację.
2. W Essentials otwórz **Island → Island apps**, włącz **TaskerIslandIntegration** i zatwierdź dostęp. Brief włącz tylko wtedy, gdy chcesz tam wyświetlać karty.
3. Otwórz Tasker Island Integration i sprawdź połączenie na ekranie **Wyspa**.

## Wtyczka Taskera

### Szybki start: wyświetl poziom baterii

1. W Taskerze utwórz zadanie i dodaj akcję **Plugin → TaskerIslandIntegration → Akcja wyspy**.
2. Otwórz ustawienia akcji ikoną ołówka i wybierz **Pigułka**. Jako **ID elementu** wpisz `battery`, a jako tekst `%BATT%`.
3. Wybierz **Dalej: opcje → Dalej: eksport → Zapisz w Taskerze** i uruchom zadanie. Kolejne uruchomienie odświeży tę samą pigułkę. To Tasker podstawi poziom baterii w miejsce `%BATT%`.

Chcesz, żeby pigułka reagowała na dotknięcie? Ustaw jej akcję dotknięcia na **Wyślij zdarzenie**. W Taskerze dodaj profil **Zdarzenie wyspy**, wybierz **Dotknięcie elementu**, a w **Filtrach** wskaż pigułkę o ID `battery`. Do profilu podepnij zadanie, które chcesz uruchamiać. [Więcej o zdarzeniach i filtrach (EN)](DOCS.md#tasker-plugin).

W kreatorze wybierz **Zacznij od szablonu**, żeby wczytać przykład. Bateria telefonu działa z wbudowaną zmienną Taskera. Temperatura w pokoju i najbliższy odjazd potrzebują danych z Twojego profilu. [Jak działają kształty kart Brief (EN)](DOCS.md#brief-cards).

W obu kreatorach przycisk **Sprawdź przed dodaniem** znajdziesz na dole, nad zapisem lub kopiowaniem do Taskera. Jeśli akcja używa zmiennych, podgląd pokazuje dane przykładowe. Wybierz **Wyślij mimo to**, żeby wyświetlić dosłowny zapis, np. `%BATT%`. Jeśli zmienna ma ustawić np. liczbę lub akcję, uruchom zadanie w Taskerze. Tam też zobaczysz prawdziwe dane.

Dotknij pola ikony, żeby przeszukać pełny katalog zaokrąglonych ikon Material lub wpisać własny znak w zakładce **Własne**. W eksporcie podgląd, zdarzenia i JSON mają osobne sekcje.

W zakładce **Profile Taskera** w menu szablonów zapiszesz gotowe profile baterii i ładowania do [importu w Taskerze](DOCS.md#sample-tasker-profiles).

## Zrzuty ekranu

### Wyspa w praktyce

<table>
  <tr>
    <th>Kompaktowa pigułka</th>
    <th>Widok rozwinięty</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/island-compact.png" alt="Pigułka transmisji na żywo" width="380"></td>
    <td align="center" valign="top"><img src="screenshots/pl-island-expanded.png" alt="Rozwinięty widok transmisji na żywo" width="380"></td>
  </tr>
</table>

<details>
<summary>Aplikacja i kreator</summary>

<table>
  <tr>
    <th>Wyspa</th>
    <th>Szablony</th>
    <th>Ustawienia</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/pl-island.png" alt="Wyspa" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/pl-templates.png" alt="Szablony" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/pl-settings.png" alt="Ustawienia" width="220"></td>
  </tr>
</table>

<table>
  <tr>
    <th>Podstawy</th>
    <th>Opcje</th>
    <th>Eksport i podgląd</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/pl-basics.png" alt="Podstawy" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/pl-options.png" alt="Opcje" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/pl-export.png" alt="Eksport i podgląd" width="220"></td>
  </tr>
</table>

</details>

## Interaktywny kreator i biblioteka konfiguracji

Ten sam kreator znajdziesz w aplikacji i w Taskerze. Możesz sprawdzić wygląd elementu, zapisać ustawienia na później albo wczytać konfigurację z pliku JSON. Do testów użyj nowego ID, żeby przypadkiem nie podmienić działającego elementu.

Nie widzisz elementu na wyspie? Otwórz w aplikacji sekcję **Nie widzisz elementu?** i sprawdź wskazane ustawienia Essentials. **Wysłano** oznacza, że polecenie wyszło z aplikacji, ale nie potwierdza, że Essentials wyświetliło element. [Instrukcja kreatora (EN)](DOCS.md#interactive-builder) · [Co oznaczają komunikaty (EN)](DOCS.md#delivery-and-sdk-limits)

## Zgodność z Essentials

Do podstawowych zastosowań możesz zostać przy zgodnej wersji oryginalnego Essentials. Dodatkowe elementy pod odtwarzaczem pojawią się tylko w wersjach, które je obsługują. Niektóre opcje, np. uruchomienie zadania po zamknięciu karty gestem lub po upływie czasu jej rozwinięcia, wymagają [wersji Essentials od Nes0x](https://github.com/Nes0x/essentials). [Szczegóły zgodności (EN)](DOCS.md#island-sdk-compatibility)

Nowe wersje sprawdzisz w **Ustawienia → Aktualizacje**. Sprawdzanie w tle jest opcjonalne.


Kolorystykę aplikacji wybierzesz w **Ustawienia → Wygląd**, niezależnie od trybu jasnego lub ciemnego. Wybierz gotową kolorystykę albo własny kolor. W polach obsługujących własne kolory możesz skorzystać z palety, wpisać kod HEX lub użyć zmiennej Taskera. [Czym różnią się kolory aplikacji od ustawień ikon w Essentials (EN)](DOCS.md#colors-and-appearance).

## O projekcie

Zrobiłem ten dodatek dla siebie, ucząc się pracy z Codexem i GitHub Copilotem. Wrzuciłem go na GitHuba, bo może komuś oszczędzi kombinowania. Jeśli coś nie działa, [zgłoś problem](https://github.com/Nes0x/TaskerIslandIntegration/issues) i napisz, co udało Ci się sprawdzić.

[Historia zmian (EN)](CHANGELOG.md) · [Kompilacja (EN)](docs/DEVELOPMENT_GUIDE.md#build) · [Opis Send Intent i JSON (EN)](DOCS.md#send-and-receive) · [Polityka bezpieczeństwa (EN)](SECURITY.md)

Do wydań dołączam archiwum kodu źródłowego i sumy kontrolne SHA-256.

[GPL-3.0-only](LICENSE) · [Informacje o licencjach i kodzie źródłowym (EN)](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md) · [Testy PR-ów i kompilacja (EN)](docs/RELEASING.md#pr-readiness-and-build)
