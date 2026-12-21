# Tasker Island Integration

[English](README.md) · **Polski**

Pokaż poziom baterii obok aparatu albo dodaj kartę z przyciskami, które uruchomią zadania w Taskerze. Tasker decyduje, co pokazać, a Essentials wyświetla to na wyspie.

[Strona projektu i przykłady](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=pl)

## Aktualizacja z wersji starszej niż 1.4.1

**Jeśli korzystasz ze starych bloków wtyczki, zrób kopię profili i [wymień bloki przed aktualizacją (EN)](DOCS.md#updating-existing-profiles).** Po aktualizacji przestaną działać. Jeśli samodzielnie ustawiałeś **Send Intent** lub **Intent Received**, [sprawdź, co zmienić w polu Action (EN)](DOCS.md#send-and-receive). Nowych bloków wtyczki nie musisz wymieniać.

<details>
<summary>Dokładne wartości dla ręcznych intentów</summary>

| Stara akcja | Nowa akcja |
| --- | --- |
| `pl.nes0x.taskerislandintergration.SEND` | `pl.nes0x.taskerislandintegration.SEND` |
| `pl.nes0x.taskerislandintergration.TAPPED` | `pl.nes0x.taskerislandintegration.TAPPED` |

W polu **Package** zostaw `pl.nes0x.taskerislandintergration`. W Send Intent w polu **Class** zostaw `pl.nes0x.taskerislandintergration.SendReceiver`.

</details>

## Wymagania i instalacja

Potrzebujesz Androida 11 lub nowszego i Essentials z obsługą aplikacji na wyspie. Oryginalny Essentials wystarczy do podstawowych funkcji. Do przykładu poniżej potrzebujesz też Taskera.

1. [Pobierz APK](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest) i zainstaluj aplikację.
2. W Essentials otwórz **Wyspa → Aplikacje na wyspie**, włącz **Tasker Island Integration** i zatwierdź dostęp.
3. Otwórz Tasker Island Integration. Na ekranie **Wyspa** sprawdź, czy widzisz napis **Essentials połączone**.

## Wtyczka Taskera

### Szybki start: wyświetl poziom baterii

1. W zadaniu Taskera dodaj **Plugin → Tasker Island Integration → Akcja wyspy** i otwórz jej ustawienia.
2. Wybierz **Pigułka**. W polu **ID elementu** wpisz `battery`, a w polu tekstu `%BATT%`.
3. Wybierz **Dalej: opcje → Dalej: eksport → Zapisz w Taskerze** i uruchom zadanie. Tasker wstawi aktualny poziom baterii. Żeby go odświeżyć, uruchom to samo zadanie ponownie.

Wolisz gotowy przykład? Wybierz **Zacznij od szablonu → Bateria telefonu**. Szablony baterii i ładowania mogą też zapisać [profil do importu w Taskerze (EN)](DOCS.md#sample-tasker-profiles).

## Interaktywny kreator i biblioteka konfiguracji

Gest możesz zacząć na podglądzie, karcie, przycisku lub pasku nawigacji. Suwaki i przewijane elementy nadal obsługują własne gesty. Przesuń w lewo na ekranie wyspy, aby otworzyć kreator. Kolejne przesunięcia prowadzą przez kroki do ustawień. Przesunięcie w prawo pozwala wrócić. Na pasku widać też inne aktywne pigułki, jeśli się mieszczą. Ikona obok podglądu pokazuje liczbę uwag.

Rozwiń pasek podglądu, żeby wypróbować przyciski, wpisywanie tekstu i przechodzenie między stronami. Podgląd niczego nie wysyła. Opcja **Sprawdź przed dodaniem** pozwala przetestować zmianę po potwierdzeniu. Dla zmiennych Taskera pokazuje przykładowe dane. Po wybraniu **Wyślij mimo to** na wyspie może pojawić się nazwa zmiennej, np. `%BATT%`. Uruchom zadanie w Taskerze, aby zobaczyć aktualną wartość. [Instrukcja kreatora (EN)](DOCS.md#interactive-builder)

**Zmienne Taskera.** Przy opcjach wyboru dotknij **%**, a przy przełączniku wybierz **⋮ → Zmienna Taskera**. Pod polem zobaczysz, jakie wartości możesz ustawić. Na przykład w polu **Kształt karty** wpisz `%ksztalt`. W Taskerze przed akcją wtyczki dodaj akcję **Variable Set**. W polu **Name** wpisz `%ksztalt`, a w polu **To** wpisz `square` lub `wide`. Dla przełączników użyj `true` albo `false`.

Ikonę lub obraz w panelu możesz wybrać z pliku, dodać z linku HTTPS albo pobrać ze zmiennej Taskera z obrazem w Base64. Aplikacja nie tworzy osobnego pliku w Pobranych.

W **Uwagach** znajdziesz rzeczy do poprawy, ograniczenia, wskazówki i ostatnie wyniki. Dotknij krótkiego komunikatu u góry, żeby zobaczyć szczegóły.

**Nic nie widać na wyspie?** Otwórz w aplikacji **Nie widzisz elementu?** i sprawdź wskazane ustawienia Essentials. **Wysłano** nie oznacza, że element został wyświetlony. [Co oznaczają komunikaty (EN)](DOCS.md#delivery-and-sdk-limits)

## Co nowego w 1.6.0?

- Rozwiń przypięty podgląd, żeby wypróbować pigułki, linie, karty Brief i ich elementy bez wysyłania. **Sprawdź przed dodaniem** pozwala przetestować element bezpośrednio na wyspie.
- Ostrzeżenia i wyniki testów znajdziesz w **Uwagach**. Przesuwaj palcem między krokami albo otwórz tylko tę kategorię opcji, której potrzebujesz.
- Wybierz obraz z plików, z bezpośredniego linku HTTPS albo ze zmiennej Taskera. Aby wyłączyć animacje przejść, włącz **Ogranicz animacje** w sekcji **Ustawienia → Wygląd**.
- Najważniejsze zmiany zobaczysz po aktualizacji. Możesz do nich wrócić w sekcji **Ustawienia → O aplikacji → Co nowego**.

[Historia zmian (EN)](CHANGELOG.md)

## Zgodność z Essentials

Włącz **Podsumowanie** w Essentials, jeśli chcesz wyświetlać tam karty. Jeśli kwadratowa karta jest szeroka, [sprawdź ustawienia Podsumowania (EN)](DOCS.md#brief-cards). Zobacz, [które funkcje zależą od wersji lub wymagają forka Nes0x (EN)](DOCS.md#island-sdk-compatibility).

Aby wyświetlić razem kartę kwadratową i szeroką, nadaj im różne ID i wybierz kształt w każdej akcji Taskera. Ponowne użycie tego samego ID aktualizuje kartę. Kształt wybrany dla dodatku w Essentials zastępuje oba ustawienia.

Po włączeniu opcji **Własna treść karty** możesz wyświetlić na karcie tytuł, obraz lub pasek postępu nawet przy wyłączonej stronie. Przyciski i pole tekstowe wymagają włączonej strony.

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

## O projekcie

Zrobiłem ten dodatek, ucząc się z Codexem i GitHub Copilotem. Jeśli coś nie działa, [zgłoś problem](https://github.com/Nes0x/TaskerIslandIntegration/issues) i napisz, co udało Ci się sprawdzić.

[Pełna dokumentacja (EN)](DOCS.md) · [Kompilacja (EN)](docs/DEVELOPMENT_GUIDE.md#build) · [Polityka bezpieczeństwa (EN)](SECURITY.md) · [Licencja GPL-3.0-only](LICENSE) · [Licencje zewnętrzne (EN)](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md)
