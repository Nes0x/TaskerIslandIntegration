# TaskerIslandIntegration

[English](#english) · [Polski](#polski)

## English

Read the [developer guide](docs/DEVELOPMENT_GUIDE.md) and [Tasker contract](DOCS.md).

### Start of session

1. Check `git status -sb`, `git remote -v` and `git log -3 --oneline`. Preserve local changes.
2. Compare the working branch with current `origin/main`. Essentials supplies the SDK. Keep host changes separate.
3. Find the affected area in the test map and read the related tests before editing.

### Verification

- Preserve the application ID, public actions, extras and saved configurations. Update both language versions of the documentation and UI together.
- Always run `python3 scripts/check_project.py` and `git diff --check` (including staged changes); review new files. The validator covers bilingual resources and project contracts. Documentation-only changes do not require Gradle.
- For code changes, use focused tests or compile the affected module locally when useful for debugging, especially for risky logic, SDK/ABI changes or regressions. Use the existing environment and cache; do not routinely run the complete test suite or assemble APKs locally just to repeat CI.
- GitHub Actions is the default final verification: submit changes to a PR and check the existing workflows for the exact head SHA. Require successful relevant CI checks before merging; fix failures, and use build-only CI or equivalent local checks when a required check is not covered. Do not start duplicate runs. Do not claim unrun checks passed.
- Full local builds/tests, offline benchmarks, provisioning and device/emulator tests are on demand (e.g. diagnosing failures, environment changes or explicit requests). Never skip compatibility or release gates; report local, CI and device results separately.
- Code PRs to main run Android CI without publishing; main pushes do not start a build. Verify direct main changes with manual build-only mode if not publishing. Manual dispatch on main defaults to build only; publication requires explicit owner approval and emulator verification. Use English Conventional Commits and release notes; preserve published tags, commit history and signing keys. See docs/RELEASING.md. Check existing runs for the SHA before dispatch. Keep keys, passwords and private Tasker profiles out of Git.

- For a new or outdated Codex environment, follow [environment setup](docs/CODEX_ENVIRONMENT.md). Use `bash scripts/verify.sh` with the appropriate mode, keeping all mandatory checks. Reuse prepared dependencies; do not clean Gradle caches without a reason.

## Polski

Przeczytaj [przewodnik programisty](docs/DEVELOPMENT_GUIDE.pl.md) i [kontrakt Taskera](DOCS.pl.md).

### Początek sesji

1. Sprawdź `git status -sb`, `git remote -v` i `git log -3 --oneline`. Zachowaj lokalne zmiany.
2. Porównaj gałąź roboczą z aktualnym `origin/main`. Repozytorium Essentials dostarcza SDK. Zmiany hosta prowadź osobno.
3. Znajdź obszar w mapie testów i przeczytaj właściwe testy przed edycją.

### Weryfikacja

- Zachowaj identyfikator aplikacji, publiczne akcje, nazwy extras i zgodność zapisanych konfiguracji. Aktualizuj obie wersje językowe dokumentacji i interfejsu razem.
- Zawsze uruchom `python3 scripts/check_project.py` i `git diff --check` (także dla zmian w indeksie); przejrzyj nowe pliki. Walidator sprawdza m.in. zasoby obu języków i kontrakty projektu. Sama dokumentacja nie wymaga Gradle.
- Przy zmianach kodu uruchamiaj lokalnie testy zmienionego obszaru lub kompilację odpowiedniego modułu, gdy pomaga to w diagnostyce, szczególnie przy ryzykownej logice, SDK/ABI lub regresjach. Korzystaj z istniejącego środowiska i cache; nie uruchamiaj rutynowo pełnego zestawu testów ani budowania APK tylko po to, by powtórzyć CI.
- GitHub Actions jest domyślną końcową weryfikacją: przekaż zmiany w PR i sprawdź istniejące przebiegi dla dokładnego SHA gałęzi PR. Przed scaleniem wymagaj sukcesu właściwych kontroli CI; napraw błędy, a przy braku wymaganej kontroli użyj CI w trybie build-only lub równoważnej kontroli lokalnej. Nie duplikuj przebiegów. Nie deklaruj zaliczenia niewykonanych kontroli.
- Pełne lokalne kompilacje/testy, benchmarki offline, przygotowanie środowiska oraz testy urządzenia/emulatora wykonuj w razie potrzeby (np. diagnostyka błędu, zmiana środowiska, jawne polecenie). Nie pomijaj kontroli kompatybilności ani warunków wydania; raportuj osobno wyniki lokalne, CI i urządzenia.
- PR z kodem do main uruchamiają CI bez publikacji; push na main nie uruchamia kompilacji. Bezpośrednie zmiany na main weryfikuj ręcznie w trybie build, jeśli nie publikujesz. Ręczne uruchomienie na main domyślnie tylko buduje APK; publikacja wymaga zgody właściciela i testu emulatora. Nowe commity i opisy wydań po angielsku (Conventional Commits). Zachowuj historię, tagi i klucze. Przed uruchomieniem sprawdź istniejące przebiegi dla SHA. Nie zapisuj kluczy, haseł ani prywatnych profili Taskera w repozytorium.

- Przy nowym lub nieaktualnym środowisku Codex skorzystaj z [instrukcji środowiska](docs/CODEX_ENVIRONMENT.md). Używaj `bash scripts/verify.sh` z właściwym trybem, zachowując obowiązkowe kontrole. Wykorzystuj przygotowane zależności; nie czyść cache Gradle bez powodu.

- Follow [ecosystem standards](docs/ECOSYSTEM_STANDARDS.md). Use config/essentials-sdk.toml as the canonical pin; README examples must match.
