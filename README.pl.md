# Tasker Island Integration

[English](README.md) · **Polski**

Pokaż na wyspie Essentials dane z **Taskera, MacroDroid lub Automate**. Wyświetl poziom baterii obok aparatu albo dodaj kartę z przyciskami.

> [!TIP]
> **Chcesz jeszcze bardziej spersonalizowaną wyspę?** Sprawdź [Nesland](https://github.com/Nes0x/Nesland), samodzielną wyspę opartą na Essentials, z wbudowaną obsługą automatyzacji.

W MacroDroid dodaj akcję lub wyzwalacz **Tasker/Locale Plugin**. W Automate użyj bloku **Plug-in action** albo **Plug-in event**. Wybierz Tasker Island Integration, skonfiguruj element i zapisz go w aplikacji, z której otwarto wtyczkę. Dostępność zmiennych i zdarzeń zależy od aplikacji. Pliki profili XML i bezpośrednie powiadomienia TAPPED w trybie bezpiecznym są przeznaczone dla Taskera. [Instrukcja](DOCS.md#automation-hosts) · [Informacje o wydaniu](RELEASE_NOTES.md)

W **Ustawieniach > Język aplikacji** możesz wybrać jeden z 41 języków. Wyszukaj go po nazwie lub kodzie. Wybrany język obowiązuje też w edytorach wtyczki.

Włącz edycję w **Ustawieniach > Tłumaczenia**. Przytrzymaj wiersz, przycisk lub etykietę w aplikacji albo edytorze wtyczki, aby porównać tekst z angielskim oryginałem. Brakujące tłumaczenia możesz uzupełniać kolejno i wyeksportować swoje zmiany do JSON. Zgłoś ten plik w [jednym PR w Island Kit](https://github.com/Nes0x/nesland-island-kit/tree/main/translations/contributions).

## Migracja do Nesland

Korzystasz już z Tasker Island Integration? Wyeksportuj istniejący profil, zadanie lub projekt Taskera jako XML. W Nesland przejdź do **Ustawienia → Kopia zapasowa → Wczytaj konfigurację → Z Tasker Island Integration**, wybierz eksport i sprawdź przekonwertowaną kopię przed wczytaniem jej w Taskerze. Obsługiwane akcje wyspy i profile zostaną dostosowane, a nieobsługiwane bloki pozostaną bez zmian.

<details>
<summary>Gdzie znaleźć migrację</summary>

<p align="center"><a href="screenshots/pl-tasker-migration.png"><img src="screenshots/pl-tasker-migration.png" width="420" alt="Menu Wczytaj konfigurację w Nesland z importem Tasker Island Integration"></a></p>

</details>

## Szybki start

Potrzebujesz Androida 11 lub nowszego i [oryginalnego Essentials](https://github.com/sameerasw/essentials) z obsługą aplikacji na wyspie. Do przykładu poniżej potrzebujesz też Taskera.

1. Zainstaluj APK z [GitHub Releases](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest).
2. W Essentials otwórz **Wyspa → Aplikacje na wyspie**, włącz **Tasker Island Integration** i zatwierdź dostęp.
3. W zadaniu Taskera dodaj **Plugin → Tasker Island Integration → Akcja Wyspy**. Wybierz **Pigułka**, wpisz `battery` jako ID i `%BATT%` jako tekst. Wybierz **Eksport → Zapisz w Taskerze** i uruchom zadanie.

Wybierz **Testuj**, aby sprawdzić element przed wysłaniem. Dotknij przypiętego podglądu, aby wypróbować przyciski w aplikacji. Między krokami przechodź za pomocą dolnej nawigacji.

Możesz wyświetlić samą linię. Zostaw puste pola tekstu i ikony pigułki, a następnie wpisz tekst linii. Kropka w pustym podglądzie pojawia się tylko w kreatorze.

Po ponownym połączeniu Essentials otrzymuje zapisane elementy, które są nadal aktywne. Oczekujący podgląd lub rozwinięcie z poprzedniego połączenia zostają anulowane.

Jeśli używasz zmiennych Taskera do wyboru akcji, typu elementu lub jego ID, podaj niepustą wartość. Pustą wartością możesz wyczyścić wyświetlany tekst.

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
    <th>Treść</th>
    <th>Opcje</th>
    <th>Eksport i podgląd</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/pl-basics.png" alt="Treść" width="220"></td>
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

[Przykłady i zrzuty ekranu](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=pl) · [Dokumentacja (EN)](DOCS.md) · [Zgodność z Essentials (EN)](DOCS.md#island-sdk-compatibility) · [Historia zmian (EN)](CHANGELOG.md) · [Licencja](LICENSE)
