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

## Wyspa w praktyce

<img src="screenshots/island-compact.png" alt="Pigułka transmisji na żywo" width="360"> <img src="screenshots/pl-island-expanded.png" alt="Rozwinięty widok wyspy" width="360">

[Przykłady i zrzuty ekranu](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=pl) · [Dokumentacja (EN)](DOCS.md) · [Zgodność z Essentials (EN)](DOCS.md#island-sdk-compatibility) · [Historia zmian (EN)](CHANGELOG.md) · [Licencja](LICENSE)
