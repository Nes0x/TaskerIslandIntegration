# Tasker Island Integration

[English](README.md) · **Polski** · [Dokumentacja](DOCS.pl.md)

[Przewodnik programisty](docs/DEVELOPMENT_GUIDE.pl.md) · [Instrukcje dla agentów](AGENTS.md#polski) · [Licencja GPL-3.0](LICENSE) · [Licencje zależności](THIRD_PARTY_NOTICES.md) · [Bezpieczeństwo](SECURITY.md)

Połącz Taskera z wyspą Essentials na Androidzie 11 lub nowszym. Tasker wysyła intencje do aplikacji, a aplikacja publikuje pigułki, karty Brief, dodatki pod odtwarzaczem i przełączniki w ustawieniach Essentials. Interakcje można odesłać do Taskera.

## Język i zgodność

Interfejs i szablony korzystają z języka Androida. Na Androidzie 13 i nowszym w ustawieniach
języka aplikacji można wybrać polski lub angielski. Dla innych języków domyślny jest angielski.

Na ekranie Wyspa sprawdzisz wersję i rozpoznany podpis Essentials. Oryginał i fork Nes0x mają
ten sam identyfikator pakietu. Aplikacja rozpoznaje podpisy wydań z GitHub. Inne podpisy, w tym
własne kompilacje, korzystają z podstawowego zestawu funkcji. [Szczegóły zgodności](DOCS.pl.md#zgodność-z-island-sdk-provider).

Nowy pakiet jest osobną aplikacją. W istniejących profilach zmień Action, Package i Class
oraz akcję odbiorczą zgodnie z instrukcją poniżej. Ponownie zatwierdź dostęp w Essentials.

W Essentials otwórz **Island → Island apps**, włącz TaskerIslandIntegration i zatwierdź dostęp.

[Interaktywny kreator, biblioteka i JSON](DOCS.pl.md#interaktywny-kreator)

## Wtyczka Taskera

W Taskerze wybierz **Zadanie → Dodaj akcję → Plugin → TaskerIslandIntegration**. Wybierz blok
i dotknij ołówka konfiguracji. Dla pigułki wpisz klucz `battery` i tekst `%BATT%`.
Wybierz **Dalej: opcje**, ustaw **tap** na `callback`, a następnie wybierz **Dalej: eksport → Zapisz w Taskerze**.
Uruchom zadanie. Aby edytować wpis, otwórz ponownie konfigurację akcji. Nie musisz dodawać
Send Intent. Przycisk testowy używa wpisanego tekstu. Tasker podstawia zmienne przy wykonaniu akcji.

| Menu | Dostępne bloki |
|---|---|
| Akcja | Utworzenie lub zmiana pigułki, karty Brief, dodatku audio albo przełącznika. Rozwinięcie, zwinięcie, pokazanie linii, usunięcie, czyszczenie, pakiet, własny JSON |
| Zapytania w akcjach | Instalacja Essentials, połączenie, wersja Essentials, fork Nes0x, aktywność wpisu, lista aktywnych wpisów |
| Profil → Zdarzenie → Plugin | Dotknięcie lub przytrzymanie pigułki, przycisk, wysłanie tekstu, rozwinięcie, zwinięcie, zamknięcie gestem, wygaśnięcie, zmiana strony lub przełącznika, upływ czasu albo dowolne zdarzenie wyspy |
| Profil → Stan → Plugin | Zainstalowane Essentials, połączenie, zainstalowany fork Nes0x, aktywny wpis |

Dla przykładu z baterią utwórz zdarzenie **Dotknięcie pigułki** z kluczem `battery`. Powiąż
zadanie z akcją **Alert → Flash** i treścią `%ti_key %ti_gesture`. Puste filtry pasują do każdego
zdarzenia danego typu. Zmienne zdarzeń to `%ti_kind`, `%ti_key`, `%ti_gesture`, `%ti_id`,
`%ti_value` i `%ti_data`. Jedno zdarzenie może uruchomić kilka profili. Zdarzenia są krótkotrwałe
i wymagają działającego Taskera.

| Zmienna | Znaczenie |
|---|---|
| `%ti_kind` | Rodzaj elementu wyspy: `item`, `brief`, `attach` lub `option` |
| `%ti_key` | Klucz identyfikujący wpis |
| `%ti_gesture` | Działanie lub gest, który wywołał zdarzenie |
| `%ti_id` | Identyfikator przycisku lub przełącznika |
| `%ti_value` | Wartość przycisku, wysłany tekst, numer strony lub stan przełącznika |
| `%ti_data` | Własne dane przypisane do wpisu |

| Zmienna zapytania | Znaczenie |
|---|---|
| `%ti_installed` | Czy aplikacja Essentials jest zainstalowana |
| `%ti_connected` | Czy aplikacja jest połączona z Essentials |
| `%ti_version` | Wersja Essentials |
| `%ti_isfork` | Czy zainstalowana wersja Essentials to fork Nes0x |
| `%ti_active` | Czy wskazany wpis jest zapisany i nie wygasł |
| `%ti_items()` | Klucze zapisanych i niewygasłych elementów wyspy |

Wyniki logiczne mają wartość `true` lub `false`. Aktywny wpis nie musi być widoczny.
Wybierz rodzaj, aby ograniczyć listę lub rozróżnić wpisy z tym samym kluczem.
Czyszczenie bez rodzaju usuwa wszystkie wpisy. Pakiet przyjmuje tablicę JSON, a własny JSON
przyjmuje obiekt. Nowe akcje podstawiają osobno teksty zagnieżdżone w JSON. Przy ręcznym tworzeniu Send Intent zadbaj o kodowanie cudzysłowów.

Host może przejąć dotknięcie lub przytrzymanie. Wybierz callback, żeby przekazać obsługiwany gest.
Rozwinięcie i zwinięcie odpowiadają utworzeniu i zwolnieniu widoku. Ponowne utworzenie widoku
może powtórzyć te zdarzenia. Zamknięcie gestem i upływ czasu wymagają obsługi przez fork.
Wpisz `callback` w `on_timeout`, żeby odebrać zdarzenie upływu czasu. Zmiana strony dotyczy
nawigacji w treści providera. Token API jest generowany automatycznie i wymagany w akcjach,
zapytaniach oraz stanach. Konfiguracje wtyczki Taskera otrzymują go automatycznie. Dla Send Intent
dołącz go jako Extra `token` albo pole głównego obiektu JSON. Usuń sekrety przed udostępnieniem
projektu Taskera. **Zezwalaj na niezaufane intencje bez tokenu** włącz tylko dla aplikacji,
które nie mogą przesłać tokenu; opcja udostępnia też zdarzenia `TAPPED` wszystkim aplikacjom.
Zapisane wcześniej akcje wtyczki trzeba raz edytować i zapisać, aby otrzymały token, albo
świadomie wybrać tryb otwarty dla zgodności.

## Szybki start z opcjonalnym Send Intent

1. W Essentials otwórz **Island → Island apps**, włącz **TaskerIslandIntegration** i zatwierdź dostęp. Włącz też widok Brief, jeśli korzystasz z kart.
2. W TaskerIslandIntegration przejdź do **Kreator → Wybierz szablon** i wybierz **Brief · kliknij i zwiń** lub **Brief · przyciski**. Możesz wysłać konfigurację testową z kreatora.
3. W Taskerze dodaj **System → Send Intent**. Ustaw Action `pl.nes0x.taskerislandintergration.SEND`, Package `pl.nes0x.taskerislandintergration`, Class `pl.nes0x.taskerislandintergration.SendReceiver`, Target **Broadcast Receiver**. Wklej skopiowane `json:{…}` w pole **Extra**.
4. Aby odebrać akcję, utwórz profil **Event → System → Intent Received** z Action `pl.nes0x.taskerislandintergration.TAPPED`. Dostępne zmienne to `%kind`, `%key`, `%gesture`, `%id`, `%value` i `%data`.

[Dokumentacja pól, akcji i zgodności z Island SDK](DOCS.pl.md)

Kreator prowadzi przez **Podstawy**, **Opcje** i **Eksport**. Szablony i import JSON są dostępne w pierwszym kroku. W ostatnim kroku możesz sprawdzić podgląd, wysłać test i skopiować gotowe Extra do Taskera.

Szablon **Brief · strony** pokazuje, jak podzielić treść na kilka ekranów. **Pakiet · pigułka i Brief** aktualizuje kilka wpisów jednym poleceniem. Dostęp Essentials można sprawdzić i cofnąć w **Ustawienia → Dostęp Essentials do Wyspy**.

W **Ustawienia → Motyw aplikacji** wybierz tryb systemowy, jasny albo ciemny.

Przykładowe Extra wyświetla pigułkę na minutę. Drugie usuwa ją wcześniej.

```text
json:{"key":"status","text":"Gotowe","tap":"callback","expire_s":60}
json:{"action":"remove","key":"status"}
```

Dołącz wygenerowany w ustawieniach token do intencji. Nie udostępniaj go w profilach Taskera.

## Kompilacja

Wymagane są JDK 21, Android SDK Platform 37.1 i Build-Tools 36.0.0. Umieść repozytoria obok siebie. W katalogu TaskerIslandIntegration wykonaj poniższe polecenia, aby użyć tej samej wersji SDK co GitHub Actions w osobnym katalogu.

```sh
git clone https://github.com/Nes0x/essentials.git ../essentials
git -C ../essentials checkout --detach 96c3ede281758291ae8643021f9a0df7106b1e42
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

Workflow **TaskerIslandIntegration · Release APK** uruchamia testy jednostkowe przed kompilacją. Po zmianach aplikacji lub konfiguracji Gradle na `main` kompiluje i testuje bez publikacji. Podpisanie i publikację uruchamia się ręcznie na main po weryfikacji wyników przeglądu i emulatora. Opcja zastąpienia wydania służy wyłącznie do podmiany prywatnego wydania testowego v1.0. Nie używaj jej dla wydania już publicznego. Zmiany samej dokumentacji nie uruchamiają tego workflow.

Wersja 1.0 ma tag `v1.0`, plik `TaskerIslandIntegration-1.0.apk` i minimalny kod wersji 1.

Dla kolejnych wydań wstępnych, przykładowo dla wersji 1.0 i kompilacji 42 tag to `v1.0-build.42`, a plik to `TaskerIslandIntegration-1.0-build.42.apk`. Opis zawiera identyfikator commitu i sumę SHA-256. Po publikacji workflow pobiera APK i porównuje go bajt po bajcie z podpisanym plikiem. Numer kompilacji GitHub Actions jest niezależny od `VERSION_CODE`.

Skonfiguruj środowisko `android-release`, wymagaj recenzentów i ogranicz jego gałęzie
wdrożeniowe do `main`. Ustaw w nim `ANDROID_RELEASE_KEYSTORE_BASE64`,
`ANDROID_RELEASE_KEYSTORE_PASSWORD` oraz `ANDROID_RELEASE_CERT_SHA256` (oczekiwany odcisk
SHA-256 certyfikatu). Zachowaj poprzedni klucz, jeśli APK ma aktualizować istniejącą instalację.
Klucz musi mieć alias `key` i to samo hasło co magazyn. Pull requesty zawsze budują wariant
bez podpisu. Na `main` brak wszystkich danych podpisu daje niepodpisany artefakt; częściowa
konfiguracja lub niezgodny odcisk przerywa workflow. Zmienna `VERSION_CODE` pozwala nadać
kolejny kod wersji.

## Licencja i kod źródłowy

Copyright (c) 2026 Nes0x. TaskerIslandIntegration jest udostępniany na warunkach GNU GPL wyłącznie w wersji 3, bez gwarancji. Zobacz [LICENSE](LICENSE) oraz [licencje zależności i informacje o kodzie źródłowym](THIRD_PARTY_NOTICES.md). Essentials SDK zachowuje licencję MIT autora. Każdy APK ma wskazaną rewizję kodu źródłowego w opisie wydania; nie rozpowszechniaj APK bez odpowiadającego mu źródła i wymaganych informacji licencyjnych.
