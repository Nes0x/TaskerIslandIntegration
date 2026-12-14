# Tasker Island Integration

[English](README.md) · **Polski**

**Przenieś swoje automatyzacje na wyspę Essentials.** Twórz dynamiczne wskaźniki, interaktywne karty i elementy sterujące za pomocą Taskera lub innej aplikacji obsługującej wysyłanie broadcast Intentów w Androidzie.

Tasker Island Integration jest pomostem między automatyzacjami a Essentials, a nie samodzielnym zamiennikiem Dynamic Island. To [Essentials](https://github.com/Nes0x/essentials) wyświetla wyspę i widok Brief, a integracja dostarcza treść i może przekazywać interakcje z powrotem do Taskera.

[Strona projektu](https://nes0x.github.io/EssentialsProjects/?lang=pl#projects) · [Przykładowe zastosowania](https://nes0x.github.io/EssentialsProjects/?lang=pl#demo) · [Pobierz APK](https://github.com/Nes0x/TaskerIslandIntegration/releases) · [Pełna dokumentacja](DOCS.pl.md) · [Zgłoś problem](https://github.com/Nes0x/TaskerIslandIntegration/issues)

## Co nowego w 1.3.0?

- **Akcja wyspy** pozwala tworzyć elementy i wydawać polecenia z jednego bloku.
- **Pobierz informacje** łączy sześć zapytań o stan połączenia, Essentials i elementy.
- **Zdarzenie wyspy** pozwala wybrać konkretne zdarzenie lub wszystkie zdarzenia oraz opcjonalne filtry rodzaju, klucza i identyfikatora.
- Starsze akcje i zdarzenia mają odpowiedni dopisek i pozostają dostępne. Nie trzeba przebudowywać działających profili Taskera.
- Kreator ma czytelniejsze nazwy, opisy elementów, ikony, klikalne etapy i cofanie krok po kroku. Aplikacja i wtyczka korzystają ze wspólnego zielonego motywu.

[Pełna lista zmian](CHANGELOG.pl.md) · [Zdarzenia Taskera i przewodnik aktualizacji](DOCS.pl.md#wtyczka-taskera-13)

## Zrzuty ekranu

Galerie poniżej przedstawiają interfejs sprzed wersji 1.3.0; obecne menu i wygląd się różnią.

### Wyspa w praktyce

<table>
  <tr>
    <th>Pigułka</th>
    <th>Widok rozwinięty z przyciskami</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002340.Tasker%20Island%20Integration~2.jpg" alt="Pigułka" width="160"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002326.Tasker%20Island%20Integration~2.jpg" alt="Widok rozwinięty z przyciskami" width="380"></td>
  </tr>
</table>

### Interfejs aplikacji

<table>
  <tr>
    <th>Stan wyspy</th>
    <th>Ustawienia</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002116.Tasker%20Island%20Integration.png" alt="Stan wyspy" width="240"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002139.Tasker%20Island%20Integration.png" alt="Ustawienia" width="240"></td>
  </tr>
</table>

### Interaktywny kreator

<table>
  <tr>
    <th>Kreator — Podstawy</th>
    <th>Kreator — Opcje</th>
    <th>Kreator — Eksport i podgląd</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002127.Tasker%20Island%20Integration.png" alt="Kreator — Podstawy" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002147.Tasker%20Island%20Integration.png" alt="Kreator — Opcje" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002156.Tasker%20Island%20Integration.png" alt="Kreator — Eksport i podgląd" width="220"></td>
  </tr>
</table>

### Wtyczka Taskera

<table>
  <tr>
    <th>Wtyczka Taskera — Akcje</th>
    <th>Wtyczka Taskera — Zdarzenia</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002254.Tasker.png" alt="Wtyczka Taskera — Akcje" width="240"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002230.Tasker.png" alt="Wtyczka Taskera — Zdarzenia" width="240"></td>
  </tr>
</table>

## Co można z tym zrobić?

| Komponent | Do czego służy | Przykład zastosowania |
| --- | --- | --- |
| Pigułka wyspy | Kompaktowy tekst i ikony, linia oraz opcjonalny widok rozwinięty | Poziom baterii, status automatyzacji lub postęp |
| Karta Brief | Karta z opcjonalną interaktywną stroną | Plan dnia lub przyciski szybkich akcji |
| Dodatek audio | Dodatkowa treść pod odtwarzaczem na zgodnym hoście | Elementy sterowania związane z multimediami |
| Przełącznik | Przełącznik w Essentials, który może zgłaszać zmiany | Włączanie i wyłączanie automatyzacji |

Są to przykłady własnych konfiguracji, a nie gotowe automatyzacje wbudowane w aplikację.

- Twórz konfiguracje w graficznym kreatorze, który dopasowuje dostępne pola i akcje do komponentu oraz jego ustawień.
- Dodawaj obsługiwane przyciski, pola tekstowe, wskaźniki postępu, obrazy i wiele stron w treści rozwiniętej.
- Używaj zmiennych Taskera do dynamicznej aktualizacji treści. Reaguj na obsługiwane gesty, przyciski i inne zdarzenia za pomocą profili Taskera.
- Aktualizuj lub usuwaj wpisy według klucza, ustawiaj czas wygaśnięcia i publikuj kilka elementów w jednym pakiecie.
- Zapisuj i ponownie wykorzystuj konfiguracje w lokalnej bibliotece albo importuj i eksportuj JSON.
- Korzystaj z polskiego lub angielskiego interfejsu oraz ciemnozielonego motywu (domyślnie), jasnego lub systemowego, wspólnego z edytorem Taskera. Wyspa, Kreator i Ustawienia mają osobne ekrany; w kreatorze dolna nawigacja jest ukryta. Ustawienia otwierają się w osobnych kategoriach. Motyw aplikacji nie zmienia kolorów skonfigurowanej treści wyspy.

## Wymagania i instalacja

- Android 11 lub nowszy.
- Essentials z obsługą providerów wyspy. Oryginał oraz [fork Nes0x](https://github.com/Nes0x/essentials) różnią się możliwościami; zobacz [zgodność z Essentials](#zgodność-z-essentials).
- Tasker, jeśli chcesz używać natywnej wtyczki oraz jej zdarzeń i stanów. Tasker nie jest wymagany do wysyłania poleceń API z innej zgodnej aplikacji Androida.

1. Pobierz APK z sekcji [Releases](https://github.com/Nes0x/TaskerIslandIntegration/releases) i zainstaluj. Android może poprosić o zgodę na instalację z tego źródła.
2. W Essentials otwórz **Island → Island apps**, włącz **TaskerIslandIntegration** i zatwierdź dostęp. Włącz też Brief, jeśli chcesz korzystać z kart.
3. Otwórz TaskerIslandIntegration. Na ekranie **Wyspa** znajdziesz wykrytą wersję Essentials. W razie problemów sprawdź **Ustawienia → Połączenie z Essentials**.

Aplikacja korzysta z języka Androida, a dla pozostałych języków domyślny jest angielski. Od Androida 13 możesz wybrać polski lub angielski w systemowych ustawieniach języka aplikacji.

## Wtyczka Taskera

### Szybki start: wyświetl poziom baterii

1. W Taskerze utwórz zadanie i wybierz **Dodaj akcję → Plugin → TaskerIslandIntegration**.
2. Wybierz **Akcja wyspy (zalecana)**, otwórz konfigurację (ikona ołówka) i wybierz Pigułka.
3. Ustaw klucz `battery` i tekst `%BATT%`.
4. Wybierz **Dalej: opcje**, ustaw akcję dotknięcia na **Wyślij zdarzenie** (`callback` w JSON), następnie wybierz **Dalej: eksport → Zapisz w Taskerze**.
5. Uruchom zadanie. Pigułka wyświetli wartość baterii przekazaną przez Taskera. Uruchom zadanie ponownie, aby zaktualizować ten sam wpis.

Nie potrzebujesz osobnej akcji Send Intent. Przycisk testowy używa wpisanego tekstu; Tasker podstawia zmienne podczas wykonywania zadania.

**Dodaj interakcję:** utwórz profil **Zdarzenie → Plugin → TaskerIslandIntegration → Zdarzenie wyspy (zalecane)**, wybierz **Dotknięcie elementu**, rodzaj Pigułka i klucz `battery`. Powiąż zadanie z akcją **Alert → Flash** z tekstem `%ti_key %ti_gesture`. Dotknij pigułki, aby wywołać zadanie, gdy host przekaże gest.

### Dostępne bloki Taskera

| Menu Taskera | Dostępne funkcje |
| --- | --- |
| Akcja | Akcja wyspy (zalecana): utwórz lub zmień element albo wybierz Polecenie; Własny JSON do zaawansowanych konfiguracji |
| Zapytania w akcjach | Pobierz informacje (zalecane): wybierz instalację, połączenie, wersję Essentials, fork, aktywny wpis lub listę aktywnych wpisów |
| Profil → Zdarzenie → Plugin | Zdarzenie wyspy (zalecane): wybierz rodzaj zdarzenia i opcjonalne filtry elementu |
| Profil → Stan → Plugin | Zainstalowane Essentials, połączenie, zainstalowany fork Nes0x, aktywny wpis |

<details>
<summary>Zmienne zdarzeń i zapytań Taskera</summary>

| Zmienna zdarzenia | Znaczenie |
| --- | --- |
| `%ti_kind` | Rodzaj wpisu: `item`, `brief`, `attach` lub `option` |
| `%ti_key` | Klucz wpisu |
| `%ti_gesture` | Zdarzenie lub gest |
| `%ti_id` | Identyfikator przycisku lub przełącznika |
| `%ti_value` | Wartość przycisku, wysłany tekst, numer strony lub stan przełącznika |
| `%ti_data` | Własne dane przypisane do wpisu |

| Zmienna zapytania | Znaczenie |
| --- | --- |
| `%ti_installed` | Czy Essentials jest zainstalowane |
| `%ti_connected` | Czy nawiązano połączenie z Essentials |
| `%ti_version` | Wersja Essentials |
| `%ti_isfork` | Czy zainstalowano fork Nes0x |
| `%ti_active` | Czy wpis jest zapisany i nie wygasł |
| `%ti_items()` | Klucze zapisanych i niewygasłych wpisów |

Starsze pojedyncze akcje tworzenia, sterowania i zapytań mają dopisek (starsza). Zapisane zadania zachowują swoje bloki i zmienne wynikowe. W nowych zadaniach wybieraj zalecane akcje; Własny JSON i stany profili pozostają osobno. Ikony pomagają rozpoznać elementy, polecenia, zdarzenia i zapytania w Taskerze oraz edytorach.

Wyniki logiczne mają wartość `true` lub `false`. Aktywny wpis nie musi być widoczny. Wybierz rodzaj, aby ograniczyć zapytanie lub rozróżnić identyczne klucze. W Zdarzeniu wyspy wybierz rodzaj zdarzenia lub pozostaw Dowolne zdarzenie. Puste filtry elementu pasują do dowolnego elementu; może pasować kilka profili. Starsze bloki są oznaczone dopiskiem (starsze) i nadal działają, także zapisane profile Dowolne zdarzenie wyspy. Nie duplikuj istniejącego profilu, chyba że chcesz uruchamiać oba zadania. Zdarzenia są krótkotrwałe i wymagają działającego Taskera.

Czyszczenie bez rodzaju usuwa wszystkie wpisy. Pakiet przyjmuje tablicę JSON, a własny JSON przyjmuje obiekt. Nowe konfiguracje wtyczki podstawiają osobno teksty zagnieżdżone w JSON.

</details>

## Interaktywny kreator i biblioteka konfiguracji

Samodzielna aplikacja oraz graficzny edytor wtyczki Taskera korzystają ze wspólnego kreatora. W aplikacji oraz zalecanej Akcji wyspy wybierasz element lub polecenie w Podstawach. Starsze bloki zachowują swój ustalony rodzaj lub polecenie.

- **Podstawy:** wybierz komponent lub szablon, wpisz jego klucz i główną treść.
- **Opcje:** ustaw odpowiednie parametry wyglądu, interakcji i czasu działania. Polecenia przechodzą od razu do eksportu.
- **Eksport:** sprawdź symulowany podgląd, wyślij rzeczywisty test po potwierdzeniu, skopiuj JSON lub Extra do Send Intent, albo zapisz akcję w Taskerze podczas edycji wtyczki.
- **Biblioteka:** zapisuj nazwane lokalne kopie, wczytuj, aktualizuj, zmieniaj nazwy, duplikuj lub usuwaj konfiguracje. Możesz również wczytać zapisane wpisy wyspy. Operacje biblioteki niczego nie publikują; Tasker zapisuje osobną kopię konfiguracji.
- **JSON:** wklej lub otwórz plik UTF-8, sprawdź i zaimportuj konfigurację, skopiuj ją lub zapisz do pliku. Podczas importu kreator informuje o nieobsługiwanych polach. Eksport i biblioteka pomijają tokeny.

Dotknij etapu na pasku kroków, aby do niego przejść. Systemowe Wstecz cofa do poprzedniego dostępnego etapu; z Podstaw wraca do Wyspy lub opuszcza edytor Taskera. Polecenia pomijają Opcje. Przechodzenie między etapami zachowuje formularz, a eksport i test nadal wymagają poprawnych pól.

Wypróbuj szablony **Brief · przyciski**, **Brief · strony** lub **Pakiet · pigułka i Brief**. Podgląd jest symulacją; układ hosta, czas działania i stan odtwarzacza mogą się różnić. Test rzeczywiście publikuje zmiany, więc używaj kluczy testowych, a konfiguracje ze zmiennymi sprawdzaj w Taskerze.

[Szczegółowy opis kreatora i reguł pól](DOCS.pl.md#interaktywny-kreator)

## API Send Intent (opcjonalnie)

Integracją możesz sterować także z Taskera bez wtyczki lub z innej aplikacji Androida, która potrafi wysłać broadcast Intent. W Taskerze skonfiguruj **System → Send Intent**:

| Pole | Wartość |
| --- | --- |
| Action | `pl.nes0x.taskerislandintergration.SEND` |
| Package | `pl.nes0x.taskerislandintergration` |
| Class | `pl.nes0x.taskerislandintergration.SendReceiver` |
| Target | Broadcast Receiver |
| Extra | Extra `json:` oraz osobne Extra `token:` |

Przykład: wyświetl pigułkę ze statusem przez 60 sekund.

```text
json:{"key":"status","text":"Gotowe","tap":"callback","expire_s":60}
```

Dodaj rzeczywisty token API z ustawień jako osobne Extra (`token:TWOJ_TOKEN`, zastępując przykładową wartość) lub jako pole `token` głównego obiektu JSON. Użyj tego samego klucza, aby zastąpić wpis, albo usuń go wcześniej:

```text
json:{"action":"remove","key":"status"}
```

Dołącz token do obu poleceń. Przy ręcznym tworzeniu JSON zadbaj o prawidłowe kodowanie cudzysłowów.

Aby odbierać callbacki w Taskerze przez Intent, utwórz profil **Event → System → Intent Received** z akcją `pl.nes0x.taskerislandintergration.TAPPED`. Dostępne zmienne to `%kind`, `%key`, `%gesture`, `%id`, `%value` i `%data` (bez prefiksu `ti_`).

[Pełne API Intent, pola JSON, polecenia i przykłady](DOCS.pl.md)

## Zgodność z Essentials

Oryginalny Essentials i fork Nes0x mogą mieć takie same nazwy i kody wersji. Aplikacja rozpoznaje hosta po identyfikatorze pakietu i certyfikacie podpisu. Nierozpoznane podpisy, w tym własne kompilacje, korzystają z podstawowego zestawu funkcji.

| Funkcja | Wymaganie |
| --- | --- |
| Podstawowa integracja z wyspą | Zgodny host Essentials i zatwierdzony dostęp |
| Dodatki audio | Host zgłasza obsługę dodatków audio |
| Czas rozwinięcia i akcja po upływie czasu (`expanded_timeout_s`, `on_timeout`) | Rozpoznany fork Nes0x z kodem wersji 76 lub nowszym (od 22.1-beta.3) |
| Callback zamknięcia gestem (`on_dismiss`) | To samo wymaganie dotyczące forka |

Zakłada się, że późniejsze wersje forka zachowują te rozszerzenia; SDK nie udostępnia dla nich osobnych flag. Inne hosty otrzymują wpisy bez nieobsługiwanych pól. Samo zamknięcie gestem (`dismissible`) i wygaśnięcie zapisanego wpisu (`expire_s`) to niezależne funkcje.

Host może przejąć dotknięcie lub przytrzymanie. Wybierz `callback`, aby przekazać obsługiwany gest. Zdarzenia rozwinięcia i zwinięcia śledzą tworzenie i zwalnianie widoku i mogą się powtarzać przy jego odtworzeniu. Użyj `on_timeout:callback` dla upływu czasu oraz zdarzenia zmiany strony do nawigacji w stronie providera.

## Bezpieczeństwo i rozwiązywanie problemów

- Aplikacja automatycznie generuje token API. Domyślnie wymagają go akcje, zapytania i stany. Wtyczka Taskera dodaje go automatycznie; starsze konfiguracje zapisane przed wprowadzeniem uwierzytelniania należy ponownie otworzyć i zapisać.
- Nie udostępniaj tokenu, prywatnych profili Taskera ani innych sekretów. W trybie zabezpieczonym callbacki są kierowane do Taskera, lecz inna aplikacja może podszyć się pod publiczną akcję `TAPPED`. Nie traktuj samych callbacków jako dowodu autentyczności.
- Opcję **Zezwalaj na niezaufane intencje bez tokenu** włączaj tylko świadomie dla zgodności. Pozwala wysyłać polecenia bez tokenu i umożliwia innym aplikacjom odczyt autentycznych callbacków.
- Jeśli wyspa jest rozłączona, sprawdź, czy provider jest włączony i zatwierdzony w Essentials. Zapisane wpisy są ponownie publikowane po wznowieniu połączenia. Dostęp można cofnąć w ustawieniach aplikacji.
- Przy migracji ze starszego pakietu zaktualizuj Action, Package, Class i akcję odbiorczą oraz ponownie zatwierdź dostęp. Nowy pakiet instaluje się jako osobna aplikacja.

[Polityka bezpieczeństwa](SECURITY.md) · [Przegląd bezpieczeństwa i ograniczenia](SECURITY_AUDIT.md)

## O projekcie

Tasker Island Integration stworzyłem początkowo na własne potrzeby. Projekt powstawał z pomocą AI, ponieważ chciałem nauczyć się, jak działają agenci AI, jak z nimi współpracować i jak przy ich pomocy rozwijać aplikację na Androida. Z czasem uznałem, że to, co zaczęło się jako prywatny projekt do nauki, może przydać się również innym, dlatego zdecydowałem się udostępnić go publicznie.

Zachęcam do przesyłania opinii, zgłoszeń błędów i propozycji w [GitHub Issues](https://github.com/Nes0x/TaskerIslandIntegration/issues). Problemy dotyczące bezpieczeństwa zgłaszaj prywatnie, zgodnie z polityką bezpieczeństwa.

## Dokumentacja dla programistów

[Przewodnik programisty](docs/DEVELOPMENT_GUIDE.pl.md) · [Instrukcje dla agentów](AGENTS.md#polski) · [Lista kontrolna przed wydaniem](docs/PRE_RELEASE_CHECKLIST.md)

## Kompilacja

Wymagane są JDK 21, Android SDK Platform 37.1 i Build-Tools 36.0.0. Umieść repozytoria obok siebie. W katalogu TaskerIslandIntegration wykonaj poniższe polecenia, aby użyć tej samej wersji SDK co GitHub Actions w osobnym katalogu.

```sh
git clone https://github.com/Nes0x/essentials.git ../essentials
git -C ../essentials checkout --detach f36b8da97bd64a51fd5eada2ac8f703ecb0eebc6
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Jeśli masz już kopię Essentials, pomiń oba polecenia Git. Gradle szuka modułów w `../essentials`, a następnie w `../essentials-main`. Inny katalog wskaż przez `-PessentialsDir=/ścieżka/do/essentials`.

Przy aktualizacji SDK możesz uruchomić `python3 scripts/sync_essentials.py` (Python 3.11+). Skrypt nadpisuje konfigurację Gradle i wrapper na podstawie `../essentials`. Przejrzyj zmiany i zaktualizuj rewizję SDK w workflow i powyższej instrukcji.

Wydanie podpisz własnym kluczem przez `KS_PATH` i `KS_PASS` (alias `key`, to samo hasło klucza i magazynu). `VERSION_CODE` pozwala nadać kod wersji wyższy od poprzedniego.

```sh
./gradlew :app:assembleRelease
```

Aktualizacja istniejącej instalacji wymaga tego samego identyfikatora pakietu i certyfikatu podpisu oraz odpowiedniego kodu wersji. Przed zmianą klucza zabezpiecz konfiguracje Taskera i ponownie zatwierdź provider w Essentials po instalacji.

### APK Release z GitHub Actions

Workflow **TaskerIslandIntegration · Android CI & Release APK** uruchamia testy jednostkowe i kompiluje release. PR z kodem i push na `develop` kompilują i testują bez publikacji; push na `main` nie uruchamia kompilacji Androida. Ręczne uruchomienie na main domyślnie buduje i podpisuje APK bez publikacji (build). Po przeglądzie wybierz draft, prerelease lub stable. Opublikowane wydania nie są zastępowane. Zobacz [zasady wydawania](docs/RELEASING.md). Zmiany samej dokumentacji nie uruchamiają tego workflow.

Wersja 1.0 ma tag `v1.0`, plik `TaskerIslandIntegration-1.0.apk` i minimalny kod wersji 1.

Dla kolejnych wydań wstępnych, przykładowo dla wersji 1.0 i kompilacji 42 tag to `v1.0-build.42`, a plik to `TaskerIslandIntegration-1.0-build.42.apk`. Opis zawiera identyfikator commitu i sumę SHA-256. Przed publikacją workflow weryfikuje bajt po bajcie pliki szkicu wydania. Numer kompilacji GitHub Actions jest niezależny od `VERSION_CODE`.

Skonfiguruj środowisko `android-release`, wymagaj recenzentów i ogranicz jego gałęzie
wdrożeniowe do `main`. Ustaw w nim `ANDROID_RELEASE_KEYSTORE_BASE64`,
`ANDROID_RELEASE_KEYSTORE_PASSWORD` oraz `ANDROID_RELEASE_CERT_SHA256` (oczekiwany odcisk
SHA-256 certyfikatu). Zachowaj poprzedni klucz, jeśli APK ma aktualizować istniejącą instalację.
Klucz musi mieć alias `key` i to samo hasło co magazyn. Pull requesty zawsze budują wariant
bez podpisu. Ręczne wydanie na `main` wymaga danych podpisu; ich brak lub niezgodny odcisk przerywa workflow. Zmienna `VERSION_CODE` pozwala nadać
kolejny kod wersji.

## Licencja i kod źródłowy

Copyright (c) 2026 Nes0x. TaskerIslandIntegration jest udostępniany na warunkach GNU GPL wyłącznie w wersji 3, bez gwarancji. Zobacz [LICENSE](LICENSE) oraz [licencje zależności i informacje o kodzie źródłowym](THIRD_PARTY_NOTICES.md). Essentials SDK zachowuje licencję MIT autora. Każdy APK ma wskazaną rewizję kodu źródłowego w opisie wydania; nie rozpowszechniaj APK bez odpowiadającego mu źródła i wymaganych informacji licencyjnych.

## Aktualizacje aplikacji

Wybierz **Ustawienia → Aktualizacje**, aby sprawdzić najnowsze stabilne wydanie na GitHubie lub włączyć
codzienne powiadomienia. Domyślnie sprawdzanie w tle jest wyłączone. Od Androida 13 zezwól na
powiadomienia. Android może odłożyć sprawdzanie do czasu połączenia z siecią. Każda nowa wersja
wywołuje jedno powiadomienie. Dotknij go, przejrzyj zmiany, pobierz APK i potwierdź instalację na
obecnej wersji. Aplikacja nie wysyła do GitHuba profili Taskera, tokenów API ani danych wyspy.
