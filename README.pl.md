# Tasker Island Integration

[English](README.md) · **Polski**

Pokaż dane z Taskera na wyspie Essentials. Wyświetl poziom baterii obok aparatu albo dodaj kartę z przyciskami, które uruchamiają zadania w Taskerze.

## Szybki start

Potrzebujesz Androida 11 lub nowszego i Essentials z obsługą aplikacji na wyspie. Do przykładu poniżej potrzebujesz też Taskera.

1. Zainstaluj APK z [GitHub Releases](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest).
2. W Essentials otwórz **Wyspa → Aplikacje na wyspie**, włącz **Tasker Island Integration** i zatwierdź dostęp.
3. W zadaniu Taskera dodaj **Plugin → Tasker Island Integration → Akcja wyspy**. Wybierz **Pigułka**, wpisz `battery` jako ID i `%BATT%` jako tekst. Wybierz **Dalej: opcje → Dalej: eksport → Zapisz w Taskerze** i uruchom zadanie.

**Aktualizujesz z wersji starszej niż 1.4.1?** Zrób kopię profili i [wymień stare bloki wtyczki przed aktualizacją (EN)](DOCS.md#updating-existing-profiles). Jeśli używasz ręcznych intentów, [sprawdź nazwy akcji (EN)](DOCS.md#send-and-receive).

<details>
<summary>Nazwy ręcznych intentów</summary>

- `pl.nes0x.taskerislandintergration.SEND` → `pl.nes0x.taskerislandintegration.SEND`
- `pl.nes0x.taskerislandintergration.TAPPED` → `pl.nes0x.taskerislandintegration.TAPPED`

Pakiet bez zmian: `pl.nes0x.taskerislandintergration`. Klasa dla Send Intent: `pl.nes0x.taskerislandintergration.SendReceiver`.

</details>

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

[Przykłady i zrzuty ekranu](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=pl) · [Dokumentacja (EN)](DOCS.md) · [Zgodność z Essentials (EN)](DOCS.md#island-sdk-compatibility) · [Historia zmian (EN)](CHANGELOG.md) · [Licencja](LICENSE)
