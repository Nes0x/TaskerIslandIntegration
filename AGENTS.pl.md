# TaskerIslandIntegration

[English](AGENTS.md)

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


- Stosuj [wspólne standardy ekosystemu](docs/ECOSYSTEM_STANDARDS.md). Rewizję SDK określa config/essentials-sdk.toml; przykłady w README muszą być zgodne.
