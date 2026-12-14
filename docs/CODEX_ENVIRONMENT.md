# Codex Cloud / Środowisko Codex

## English

Create a private reusable Codex Cloud environment for this repository. Provide JDK 21, Python 3, Git and Android command-line tools; set JAVA_HOME, PATH and ANDROID_HOME consistently. Review required Android SDK licenses before accepting them. Run the install script from the repository root:

```bash
bash scripts/setup.sh
```

This installs missing Android SDK packages (compile platform is read from the build file; Build Tools default to 36.0.0), runs the documented checks and warms Gradle caches using real unit tests and a debug APK. Use the Gradle wrapper; do not clean caches or install a separate Gradle version unnecessarily. Tasker requires the exact Essentials revision from README.md. The script creates ../essentials only if absent; if it already exists at a different revision or has edited SDK modules, use a separate checkout with ESSENTIALS_DIR. Never reset an existing checkout. If using a custom path, keep ESSENTIALS_DIR available to verify.sh and use -PessentialsDir for direct Gradle calls.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline
```

Use the static mode for documentation-only work only when allowed by AGENTS.md; retain all mandatory checks. Use tests for code changes and full for build verification; offline is a cache diagnostic, not a guarantee of build success. Evaluate --build-cache with repeated builds before enabling it by default. Configuration cache remains opt-in until validated. Report real results separately from device and CI checks. No signing secrets or releases are needed. Publish the tested environment in Codex Cloud and republish after changes to required tools or dependencies. The repository alone cannot publish the environment.

## Polski

Utwórz prywatne środowisko Codex Cloud dla tego repozytorium. Zapewnij JDK 21, Python 3, Git i narzędzia wiersza poleceń Android SDK; ustaw JAVA_HOME, PATH oraz ANDROID_HOME. Przejrzyj wymagane licencje SDK przed ich akceptacją. W katalogu głównym uruchom:

```bash
bash scripts/setup.sh
```

Skrypt instaluje brakujące pakiety SDK (platforma z konfiguracji kompilacji, domyślne Build Tools 36.0.0), uruchamia kontrole, testy i buduje APK debug, przygotowując cache Gradle. Używaj Gradle Wrapper, nie czyść cache bez potrzeby. Tasker wymaga dokładnej rewizji Essentials z README.md. Skrypt tworzy ../essentials wyłącznie, gdy katalog nie istnieje. Przy innej rewizji lub lokalnych zmianach SDK użyj osobnego klonu wskazanego przez ESSENTIALS_DIR. Nie resetuj istniejącego klonu. Przy własnej ścieżce zachowaj ESSENTIALS_DIR dla verify.sh, a przy bezpośrednim Gradle używaj -PessentialsDir.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline
```

Tryb static stosuj do dokumentacji tylko, gdy pozwala na to AGENTS.md; zachowaj obowiązkowe kontrole. Tryb tests uruchamia testy, full także buduje APK debug. Offline służy do sprawdzania cache i nie gwarantuje sukcesu. Przetestuj --build-cache na powtarzanych kompilacjach przed domyślnym włączeniem. Configuration Cache pozostaw opcjonalny do czasu weryfikacji. Raportuj rzeczywiste wyniki oddzielnie od CI i testów urządzenia. Nie dodawaj kluczy podpisujących ani nie publikuj aplikacji. Opublikuj przetestowane środowisko w Codex Cloud i aktualizuj je po zmianach narzędzi lub zależności. Repozytorium nie może samodzielnie opublikować środowiska.
