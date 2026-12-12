# Utrzymanie Nes0x/essentials

[Repozytorium](https://github.com/Nes0x/essentials) · [Actions](https://github.com/Nes0x/essentials/actions) · [APK](https://github.com/Nes0x/essentials/releases) · [Wydania oryginału](https://github.com/sameerasw/essentials/releases)

## Gdzie trafia zmiana

| Rodzaj pracy | Gałąź robocza | Cel |
|---|---|---|
| Poprawka lub funkcja forka | `fix/<temat>` lub `feat/<temat>` | PR do `Nes0x/essentials:main` |
| Aktualizacja wydania | `migration/<tag>-<sha>` | Przegląd i merge do `main` z historią upstream |
| Wkład do oryginału | Osobna gałąź na bazie upstream | [CONTRIBUTING](../CONTRIBUTING.md) i `sameerasw/essentials:develop` |

Jeden PR powinien mieć jeden cel. W opisie podaj zmianę widoczną dla użytkownika,
zakres testów i ryzyko regresji. Otwarte prace prowadź w Issues. Historię odtwarzaj
z commitów i PR. Instrukcje rozpoczynania sesji są w [AGENTS.md](../AGENTS.md).

## Mapa różnic i kontroli

Nazwy klas można wyszukać poleceniem `git ls-files '*NazwaKlasy.kt'`.
Punktem wyjścia dla kodu aplikacji jest [pakiet Essentials](../app/src/main/java/com/sameerasw/essentials).

| Obszar | Gdzie zacząć | Co sprawdzić po zmianie |
|---|---|---|
| Powiadomienia i dymki | `NotificationListener`, `NotificationsPlugin`, `BubblePolicy`, `NotificationRepostFilter` | `ConversationNotificationTest`, ponowne wysłanie, otwarty dymek, blokada ekranu i tryb Nie przeszkadzać |
| Kolejka i czas wyświetlania | `IslandController`, `IslandCoordinator`, `NotificationTimingSettings` | `IslandControllerTest`, przytrzymanie, czas dla aplikacji i powrót do wartości globalnej |
| Zegar i nagrywanie ekranu | `ChronometerRepository`, `ClockNotification`, `ScreenRecordingNotification` | `ClockNotificationTest`, `ScreenRecordingNotificationTest`, start, pauza i zakończenie |
| Wtyczki Island | `CalendarPlugin`, `FlashlightPlugin`, `TimerPlugin`, `NavigationPlugin` | Na urządzeniu sprawdź wyświetlenie, aktualizację i zniknięcie wpisu |
| SDK i TaskerIsland | `IslandPayload`, `PayloadValidator`, `RemoteItemMapper` | Starszy payload bez rozszerzeń oraz `expandedTimeoutMs`, `onExpandedTimeout` i `onDismiss` |
| Teksty i wyszukiwanie | `values/strings.xml`, `values-pl/strings.xml`, `FeatureRegistry` | Walidator, `DeepLinksTest`, wyszukiwanie opcji i odmiana liczebników po polsku |

### Ustawienia Island

Źródłem kluczy jest `SettingsRepository.kt`. Zmiana nazwy lub typu wymaga sprawdzenia
migracji istniejących preferencji. Pełną kopię aplikacji i udostępnianie konfiguracji
Island testuj osobno. Przy pełnym zastąpieniu kopią brakujące klucze mogą zniknąć.

| Klucz | Typ i wartość domyślna |
|---|---|
| `island_bubbles` | Tekst, domyślnie `show`, pozostałe tryby `open` i `all` |
| `island_notif_touch_pause` | Boolean, `true` |
| `island_notif_conversations` | Boolean, `false` |
| `island_notif_skip_shown` | Boolean, `true` |
| `island_notif_durations` | Tekst JSON, domyślnie pusta mapa, pakiet → 2000–60000 ms |

Nazwy pakietów mogą ujawnić zainstalowane aplikacje. W testach i publicznych
przykładach stosuj fikcyjne dane. Po aktualizacji sprawdź eksport i odtworzenie
wszystkich pięciu opcji oraz import konfiguracji z oryginału.

## Aktualizacja z oryginału

1. [Kontrola upstream](../.github/workflows/upstream-check.yml) codziennie sprawdza
   opublikowane wydania, w tym bety. Sam commit na `main` lub `develop` autora
   nie jest podstawą migracji.
2. Odczytaj podsumowanie przebiegu. Jeśli jest nowa gałąź `migration/`, sprawdź
   wynik walidacji tłumaczeń i otwórz PR do `main`. Konflikt lub zmiana workflow
   zatrzymuje automatyczne wypchnięcie gałęzi i wymaga ręcznego przeglądu.
3. Porównaj zmiany z mapą powyżej. Zachowaj polskie teksty w `values-pl`.
   Plik `values-pl-rPL/strings.xml` ma pusty element `resources`, aby Android
   dziedziczył polskie tłumaczenia. Przenieś nowe wpisy do bazowego pliku polskiego.
4. Po testach użyj merge z zachowaniem rodziców. Squash migracji utraci informację
   o przodku wykorzystywaną przez `git merge-base --is-ancestor`.

Aby sprawdzić bazę bez zmiany gałęzi, uruchom z katalogu repozytorium
(wymagane Git i zalogowany GitHub CLI):

```bash
(
  set -eu
  tag=$(gh api repos/sameerasw/essentials/releases --jq '[.[] | select(.draft == false)] | max_by(.published_at).tag_name')
  git fetch --no-tags https://github.com/sameerasw/essentials.git "refs/tags/$tag"
  release=$(git rev-parse 'FETCH_HEAD^{commit}')
  echo "$tag $release"
  git log --oneline "HEAD..$release"
  git diff --stat "$release...HEAD"
)
```

Log pokazuje brakujące commity wydania. Statystyka pokazuje zmiany po stronie
forka od wspólnego przodka. Przy płytkim klonie najpierw uzupełnij historię.

## Kontrole i wydania

Z katalogu głównego, przy JDK 21 i Android SDK zgodnym z `app/build.gradle.kts`:

```bash
git diff --check
python3 scripts/validate_strings.py --strict
bash gradlew --no-daemon testDebugUnitTest :app:assembleDebug
```

Dla zmian tylko w dokumentacji sprawdź odnośniki i diff. Dla zmian tłumaczeń
uruchom walidację, a dla SDK sprawdź starszego klienta. Wynik testów jednostkowych
nie potwierdza działania usług na urządzeniu.

| Workflow | Kiedy go używać |
|---|---|
| [Android CI](../.github/workflows/ci.yml) | Testy i Debug APK na PR obejmującym kod, push na `develop` lub celowa diagnostyka ręczna |
| [Validate Translations](../.github/workflows/validate-translations.yml) | Sprawdzenie tłumaczeń na PR, także przy etykiecie `translations` pomijającej Android CI |
| [Release APK](../.github/workflows/fork-release.yml) | Push na `main` pasujący do filtrów ścieżek albo ręczne wydanie z `main` |

Release wykonuje walidację, testy jednostkowe debug i kompilację Release.
Po podpisaniu job `publish` pobiera istniejący artefakt i weryfikuje bajty APK po publikacji.
Bez sekretów podpisu pozostaje tylko niepodpisany artefakt. Sprawdź oba zadania.
Wydania forka są oznaczane jako prerelease. Numer przebiegu identyfikuje kompilację,
a możliwość aktualizacji Androida zależy także od podpisu i `versionCode`.

Przed ponowieniem sprawdź wszystkie typy zdarzeń dla commita:

```bash
gh run list -R Nes0x/essentials --commit "$(git rev-parse HEAD)" --json workflowName,event,status,conclusion,url
```

Ponów błędne zadanie istniejącego przebiegu, jeśli to wystarcza. Nowy ręczny
przebieg Release ma kolejny numer i może utworzyć kolejne wydanie.
