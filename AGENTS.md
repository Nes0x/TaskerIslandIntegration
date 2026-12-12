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
- Run `python3 scripts/check_project.py`, `./gradlew :app:testDebugUnitTest` and `git diff --check`. Review new and staged files. Report CI and device tests separately.
- A push to main builds without publishing. Only manual dispatch on main can publish a signed APK after emulator verification. Check existing runs for the SHA before dispatch. Keep keys, passwords and private Tasker profiles out of Git.

## Polski

Przeczytaj [przewodnik programisty](docs/DEVELOPMENT_GUIDE.pl.md) i [kontrakt Taskera](DOCS.pl.md).

### Początek sesji

1. Sprawdź `git status -sb`, `git remote -v` i `git log -3 --oneline`. Zachowaj lokalne zmiany.
2. Porównaj gałąź roboczą z aktualnym `origin/main`. Repozytorium Essentials dostarcza SDK. Zmiany hosta prowadź osobno.
3. Znajdź obszar w mapie testów i przeczytaj właściwe testy przed edycją.

### Weryfikacja

- Zachowaj identyfikator aplikacji, publiczne akcje, nazwy extras i zgodność zapisanych konfiguracji. Aktualizuj obie wersje językowe dokumentacji i interfejsu razem.
- Uruchom `python3 scripts/check_project.py`, `./gradlew :app:testDebugUnitTest` oraz `git diff --check`. Sprawdź również nowe pliki i indeks. Opisz osobno wyniki CI i testów na urządzeniu.
- Push na main kompiluje bez publikacji. Tylko ręczne uruchomienie na main może wydać podpisany APK po teście emulatora. Przed uruchomieniem sprawdź istniejące przebiegi dla SHA. Nie zapisuj kluczy, haseł ani prywatnych profili Taskera w repozytorium.
