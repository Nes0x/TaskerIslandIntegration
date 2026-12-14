# Codex Cloud / Środowisko Codex

## English

Use `bash scripts/codex-install.sh` as the saved installation command on
`chore/codex-environment` until PR #4 merges. For startup use
[tasker-cloud](../.agents/skills/tasker-cloud/SKILL.md). Keep the checkout,
`/workspace/.gradle`, `~/.m2/repository` (Robolectric), Android tools, Corretto and the pinned SDK between sessions.
Sourcing the environment sets defaults of two Gradle workers and in-process Kotlin.

For Codex Cloud, use a dedicated environment with this repository only. From its actual checkout directory run `bash scripts/codex-install.sh`. The installer uses the same verified-download bootstrap as Essentials (Corretto 21 and Android CLI), sets workspace-local paths, prepares a separate checkout of the exact SDK pin, and warms Gradle with two workers, Kotlin in-process and --build-cache. Before direct Gradle calls source scripts/codex-env.sh; it exports the SDK directory via ORG_GRADLE_PROJECT_essentialsDir. Keep the standard package domains enabled, including dl.google.com and Maven Central; allow corretto.aws and github.com if required for the pinned SDK checkout. Review Android SDK terms before accepting licenses. Test offline once in a new session, not on every startup; Robolectric may require extra cached artifacts. Do not publish until verification succeeds.

Create a private reusable Codex Cloud environment for this repository. Provide JDK 21, Python 3, Git and Android command-line tools; set JAVA_HOME, PATH and ANDROID_HOME consistently. Review required Android SDK licenses before accepting them. Run the install script from the repository root:

```bash
bash scripts/setup.sh
```

This installs missing Android SDK packages (compile platform is read from the build file; Build Tools default to 36.0.0), runs the documented checks and warms Gradle caches using real unit tests and a debug APK. Use the Gradle wrapper; do not clean caches or install a separate Gradle version unnecessarily. Tasker requires the exact Essentials revision from README.md. The script creates ../essentials only if absent; if it already exists at a different revision or has edited SDK modules, use a separate checkout with ESSENTIALS_DIR. Never reset an existing checkout. If using a custom path, keep ESSENTIALS_DIR available to verify.sh and use -PessentialsDir for direct Gradle calls.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline --build-cache
```

Follow AGENTS.md: static checks are the local baseline, focused local Gradle checks are optional when useful, and GitHub Actions performs final verification of the PR. The tests/full modes are available for deliberate local diagnostics, not mandatory on every change. Offline verification is only for cache/environment diagnostics. Evaluate --build-cache with repeated builds before enabling it by default. Configuration cache remains opt-in until validated. Report real results separately from device and CI checks. No signing secrets or releases are needed. Publish the tested environment in Codex Cloud and republish after changes to required tools or dependencies. The repository alone cannot publish the environment.

## Polski

Do czasu scalenia PR #4 ustaw gałąź `chore/codex-environment` i zapisz
`bash scripts/codex-install.sh` jako polecenie instalacyjne. Na starcie używaj
[tasker-cloud](../.agents/skills/tasker-cloud/SKILL.md). Zachowaj między sesjami
repozytorium, `/workspace/.gradle`, `~/.m2/repository` (Robolectric), narzędzia Androida, Corretto i przypięty SDK.
Wczytanie środowiska domyślnie ustawia dwa workery Gradle i Kotlin w procesie Gradle.

Dla Codex Cloud użyj osobnego środowiska zawierającego wyłącznie to repozytorium. Z rzeczywistego katalogu repozytorium uruchom `bash scripts/codex-install.sh`. Instalator wykorzystuje mechanizm pobierania z kontrolą sum z Essentials (Corretto 21 i Android CLI), ustawia ścieżki w workspace, przygotowuje osobny klon dokładnej rewizji SDK i rozgrzewa Gradle z dwoma workerami, Kotlinem w procesie Gradle i --build-cache. Przed bezpośrednim Gradle wczytaj scripts/codex-env.sh; eksportuje ścieżkę SDK przez ORG_GRADLE_PROJECT_essentialsDir. Zachowaj domeny pakietów, m.in. dl.google.com i Maven Central; zezwól na corretto.aws i github.com, jeśli wymagane do pobrania SDK. Przejrzyj warunki Android SDK przed akceptacją. Test offline wykonaj kontrolnie raz w nowej sesji, nie przy każdym starcie; Robolectric może wymagać dodatkowych artefaktów w cache. Nie publikuj środowiska przed weryfikacją.

Utwórz prywatne środowisko Codex Cloud dla tego repozytorium. Zapewnij JDK 21, Python 3, Git i narzędzia wiersza poleceń Android SDK; ustaw JAVA_HOME, PATH oraz ANDROID_HOME. Przejrzyj wymagane licencje SDK przed ich akceptacją. W katalogu głównym uruchom:

```bash
bash scripts/setup.sh
```

Skrypt instaluje brakujące pakiety SDK (platforma z konfiguracji kompilacji, domyślne Build Tools 36.0.0), uruchamia kontrole, testy i buduje APK debug, przygotowując cache Gradle. Używaj Gradle Wrapper, nie czyść cache bez potrzeby. Tasker wymaga dokładnej rewizji Essentials z README.md. Skrypt tworzy ../essentials wyłącznie, gdy katalog nie istnieje. Przy innej rewizji lub lokalnych zmianach SDK użyj osobnego klonu wskazanego przez ESSENTIALS_DIR. Nie resetuj istniejącego klonu. Przy własnej ścieżce zachowaj ESSENTIALS_DIR dla verify.sh, a przy bezpośrednim Gradle używaj -PessentialsDir.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline --build-cache
```

Stosuj AGENTS.md: lekkie kontrole są lokalną podstawą, ukierunkowane testy Gradle lub kompilacja są opcjonalne, gdy pomagają, a GitHub Actions wykonuje końcową weryfikację PR. Tryby tests/full służą świadomej diagnostyce lokalnej, nie są obowiązkowe przy każdej zmianie. Offline służy tylko diagnostyce cache/środowiska. Przetestuj --build-cache na powtarzanych kompilacjach przed domyślnym włączeniem. Configuration Cache pozostaw opcjonalny do czasu weryfikacji. Raportuj rzeczywiste wyniki oddzielnie od CI i testów urządzenia. Nie dodawaj kluczy podpisujących ani nie publikuj aplikacji. Opublikuj przetestowane środowisko w Codex Cloud i aktualizuj je po zmianach narzędzi lub zależności. Repozytorium nie może samodzielnie opublikować środowiska.
