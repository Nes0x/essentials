# Utrzymanie Nes0x/essentials

[English](FORK.md) · [Polski](FORK.pl.md) · [Reguły i powiadomienia](ISLAND_FORK.pl.md)

[Repozytorium](https://github.com/Nes0x/essentials) · [Actions](https://github.com/Nes0x/essentials/actions) · [APK](https://github.com/Nes0x/essentials/releases) · [Wydania oryginału](https://github.com/sameerasw/essentials/releases)

## Gdzie trafia zmiana

| Rodzaj pracy | Gałąź robocza | Cel |
|---|---|---|
| Poprawka lub funkcja forka | `fix/<temat>` lub `feat/<temat>` | PR do `Nes0x/essentials:main` |
| Aktualizacja wydania | `migration/<tag>-<sha>` | Przegląd i merge do `main` z historią upstream |
| Wkład do oryginału | Osobna gałąź na bazie upstream | [zasady upstreamu](https://github.com/sameerasw/essentials/blob/main/CONTRIBUTING.md) i `sameerasw/essentials:develop` |

Jeden PR powinien mieć jeden cel. W opisie podaj zmianę widoczną dla użytkownika,
zakres testów i ryzyko regresji. Otwarte prace prowadź w Issues. Historię odtwarzaj
z commitów i PR. Instrukcje rozpoczynania sesji są w [AGENTS.md](../AGENTS.md).

## Zgłoszenia i plan pracy

[GitHub Issues](https://github.com/Nes0x/essentials/issues) jest wspólną listą prac.
Użyj formularza [błędu](https://github.com/Nes0x/essentials/issues/new?template=bug_report.yml)
lub [propozycji](https://github.com/Nes0x/essentials/issues/new?template=feature_request.yml).
Jeśli moduł jest wyłączony, właściciel włącza go w Settings → General → Features → Issues.

- [Błędy](https://github.com/Nes0x/essentials/issues?q=is%3Aissue+is%3Aopen+label%3Abug) powinny zawierać numer kompilacji, kroki, oczekiwany wynik i wersję Androida.
- [Propozycje](https://github.com/Nes0x/essentials/issues?q=is%3Aissue+is%3Aopen+label%3Aenhancement) powinny określać problem i warunek ukończenia.
- Przed utworzeniem wpisu sprawdź duplikaty. Powiąż PR przez `Closes #numer`, jeżeli rozwiązuje całe zgłoszenie.

## Mapa różnic i kontroli

Nazwy klas można wyszukać poleceniem `git ls-files '*NazwaKlasy.kt'`.
Punktem wyjścia dla kodu aplikacji jest [pakiet Essentials](../app/src/main/java/com/sameerasw/essentials).

| Obszar | Gdzie zacząć | Co sprawdzić po zmianie |
|---|---|---|
| Aktualizacje | UpdateRepository, AppUpdateWorker, SettingsActivity | UpdateRepositoryTest, kanał stabilny i testowy, awarie obu źródeł osobno. Pobieranie wymaga wyższego numeru kompilacji forka i zgodnego APK. Wersja oryginału jest wyłącznie informacyjna. |
| Ikony paska stanu | StatusBarIconRegistry, StatusBarIconUtils, StatusBarIconHandler, StatusBarIconViewModel | `StatusBarIconBlacklistPolicyTest`: zachowanie wpisów SystemUI Tuner i innych narzędzi po zmianie ustawień, resecie i aktualizacji sieci; opcjonalne ukrywanie `ims` na Motoroli po restarcie procesu/telefonu bez wyłączania IMS. |
| Reguły wyspy | `IslandDisplayPolicy`, `IslandRuleEditor`, `IslandCoordinator`, `IslandController` | `IslandDisplayPolicyTest`, `IslandControllerTest`, porównanie „Sprawdź zachowanie” z obrotem, pełnym ekranem, zmianą aplikacji i stosem z dwóch źródeł; COMPACT oraz COMPACT_INLINE przy włączonym i wyłączonym dodatkowym dymku |
| Położenie wyspy | IslandRoot, CompactTemplate | CompactPositionTest, zwijanie z powiadomieniami i bez nich, przełączanie wyśrodkowania wizualnego, dymek po obu stronach |
| Powiadomienia i dymki | `NotificationView`, `NotificationListener`, `NotificationsPlugin`, `BubblePolicy`, `NotificationRepostFilter` | `ConversationNotificationTest`, wiadomości z tym samym czasem, edycje ze zmienionym czasem i kolejne odpowiedzi, brak pulsowania i wygaszania ikon przy zmianie karty, przełączanie aplikacji przy kilku ikonach, powrót po ukryciu stosu, ponowne wysłanie, otwarty dymek, blokada ekranu i tryb Nie przeszkadzać |
| Kolejka i czas wyświetlania | `IslandController`, `IslandCoordinator`, `NotificationTimingSettings` | `IslandControllerTest`, przytrzymanie, czas dla aplikacji i powrót do wartości globalnej |
| Zegar i nagrywanie ekranu | `ChronometerRepository`, `ClockNotification`, `ScreenRecordingNotification` | `ClockNotificationTest`, `ScreenRecordingNotificationTest`, start, pauza i zakończenie |
| Wtyczki Island | `CalendarPlugin`, `FlashlightPlugin`, `TimerPlugin`, `NavigationPlugin` | Na urządzeniu sprawdź wyświetlenie, aktualizację i zniknięcie wpisu |
| SDK i TaskerIsland | `IslandPayload`, `PayloadValidator`, `RemoteItemMapper` | Starszy payload bez rozszerzeń oraz `expandedTimeoutMs`, `onExpandedTimeout` i `onDismiss` |
| Widoki dostawców | `RemoteSurfaceSession`, `RemoteSurfaceLifetime` | `RemoteSurfaceLifetimeTest`; rozłączenie i ponowne połączenie, spóźnione odpowiedzi, ograniczone ponowienia, zmiana rozmiaru i zwolnienie widoku |
| Moduły aplikacji | ModulePreferences, ModuleRegistry, ModuleCatalog | ModulePreferencesTest, ModuleRegistryTest. Zmień widoczność zakładki przy zapisanych nieznanych identyfikatorach, przywróć kategorię z wyłączeniami i sprawdź potwierdzenie każdego profilu. |
| Teksty i wyszukiwanie | `values/strings.xml`, `values-pl/strings.xml`, `FeatureRegistry` | Walidator, `DeepLinksTest`, wyszukiwanie opcji i odmiana liczebników po polsku |

### Ustawienia Island

Klucze, tryby dymków, wartości domyślne i zakresy grupuje
`ForkNotificationSettings.kt`. `SettingsRepository.kt` zachowuje dotychczasowe nazwy stałych.
Przy dodawaniu klucza uzupełnij tabelę i `ForkNotificationSettingsTest`. Zmiana nazwy lub typu wymaga sprawdzenia
migracji istniejących preferencji. Pełną kopię aplikacji i udostępnianie konfiguracji
Island testuj osobno. Przy pełnym zastąpieniu kopią brakujące klucze mogą zniknąć.

| Klucz | Typ i wartość domyślna |
|---|---|
| `island_display_rules_v1` | Tekst, domyślnie pusty. Każdy wiersz zawiera tryb ekranu, grupę, pakiet źródłowy, pakiet na ekranie i sposób wyświetlania. W pierwszych czterech polach można zapisać alternatywy oddzielone przecinkiem (puste pola grupy i aplikacji oznaczają brak ograniczeń). Pojedyncze wybory zachowują dotychczasowy format. Starsze wersje nie obsługują wielokrotnego wyboru. Opcjonalna flaga `SHOW` oznacza wszystkie trzy wyjątki; `SHOW_LANDSCAPE`, `SHOW_FULLSCREEN` i `SHOW_OWNER` wybierają je niezależnie. `COMPACT_INLINE` pozostawia ikony powiadomień na wyspie mimo włączonego dodatkowego dymka; dotychczasowe reguły `COMPACT` zachowują działanie. Flaga `OFF` wstrzymuje regułę. |
| `island_bubbles` | Tekst, domyślnie `show`, pozostałe tryby `open` i `all` |
| `island_notif_touch_pause` | Boolean, `true` |
| `island_notif_conversations` | Boolean, `false` |
| `island_notif_hub_panel` | Boolean, false |
| `island_notif_skip_shown` | Boolean, `true` |
| `island_notif_keep_reading` | Boolean, `false`; ręcznie rozwinięte powiadomienie pozostaje otwarte. |
| `island_notif_durations` | Tekst JSON, domyślnie pusta mapa, pakiet → 2000–60000 ms |

W ustawieniach zachowania pierwsza pasująca reguła na liście określa reakcję na
automatyczne żądanie. Kolejność wynika ze źródła, aplikacji na ekranie, grupy
i trybu (dokładne połączenie, stan pełnego ekranu, orientacja, dowolny).
Reguła pomija wyłącznie zaznaczone ograniczenia; dotychczasowe `SHOW` oznacza wszystkie trzy wyjątki. Na przykład
przy ukrywaniu na pełnym ekranie wybierz powiadomienia, jedną linię, źródło
i zaznacz wyjątek dla pełnego ekranu, aby dopuścić tylko ten komunikator. Blokada ekranu, panel
powiadomień, orientacja urządzeń składanych i ograniczenia poszczególnych
elementów nadal obowiązują. Podgląd zakłada, że te warunki są spełnione.

Nazwy pakietów mogą ujawnić zainstalowane aplikacje. W testach i publicznych
przykładach stosuj fikcyjne dane. Po aktualizacji sprawdź eksport i odtworzenie
wszystkich ośmiu opcji oraz import konfiguracji z oryginału.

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

Dla forka stosuj zasady weryfikacji z [AGENTS.pl.md](../AGENTS.pl.md): lekkie kontrole lokalnie, pełna weryfikacja Android w CI dla PR. Poniższe polecenie Gradle to opcjonalna pełna diagnostyka lokalna, nie obowiązek w każdej sesji. Z katalogu głównego, przy JDK 21 i Android SDK zgodnym z `app/build.gradle.kts`:

```bash
git diff --check
python3 scripts/check_fork.py
python3 scripts/validate_strings.py --strict
bash gradlew --no-daemon testDebugUnitTest :app:assembleDebug
```

Dla zmian tylko w dokumentacji sprawdź odnośniki i diff. Dla zmian tłumaczeń
uruchom walidację, a dla SDK sprawdź starszego klienta. Wynik testów jednostkowych
nie potwierdza działania usług na urządzeniu.

| Workflow | Kiedy go używać |
|---|---|
| [Android CI & Release APK](../.github/workflows/fork-release.yml) | PR z kodem do main lub ręczna kompilacja, szkic i jawna publikacja; PR tylko z dokumentacją nie uruchamia kompilacji Androida |
| [Documentation & Validation](../.github/workflows/validate-translations.yml) | Sprawdzenie zgodności kluczy z tabelą, dziedziczenia pl-PL oraz tłumaczeń na PR i zmianach dokumentacji |
| [Copilot Setup Steps](../.github/workflows/copilot-setup-steps.yml) | Przygotowanie środowiska agenta Copilot i cache zależności; [instrukcja środowiska](CODEX_ENVIRONMENT.md) |

Scalaj zmiany kodu przez commit scalający. CI przechowuje niepodpisany APK przez siedem dni. Ręczne uruchomienie na main sprawdza drugiego rodzica commitu. Wykorzystuje APK z PR w tym samym repozytorium tylko przy zgodności drzewa Git i ustawień wersji, dostępności pliku oraz po udanych testach jednostkowych i teście emulatora Androida 14. Wydanie zachowuje numer pierwotnej kompilacji. Brak pliku, jego wygaśnięcie lub bezpośrednia zmiana na main wymagają nowej kompilacji i testów. Niezgodność sumy kontrolnej zatrzymuje podpisywanie. Źródła i opis wydania zawsze pochodzą z main. PR dotyczący wyłącznie dokumentacji przechodzi Documentation & Validation bez kompilacji Androida.

Przy kolejnej kompilacji tej samej wersji bazowej zachowaj versionName i versionCode. Aktualizator porównuje FORK_BUILD. Numer kompilacji musi być wyższy od opublikowanego. Nie obniżaj versionCode. Zmiany wersji bazowej sprawdź w tym samym PR co aktualizację.

Release buduje niepodpisany APK i sprawdza ustawienia oraz tłumaczenia. Równolegle osobne zadanie uruchamia testy jednostkowe i buduje wariant Debug. Po jego sukcesie rusza test na emulatorze Androida 14. Podpisanie wymaga powodzenia zarówno zadania Release, jak i testu na emulatorze. Podpisywanie na main używa dotychczasowego klucza. Domyślny tryb build nie publikuje; jawny tryb wydania najpierw tworzy i weryfikuje szkic. Brak sekretów blokuje podpis i publikację. Zobacz [zasady wydawania](RELEASING.md). Numer przebiegu identyfikuje kompilację, a możliwość aktualizacji zależy od podpisu i `versionCode`.

Przed ponowieniem sprawdź wszystkie typy zdarzeń dla commita:

```bash
gh run list -R Nes0x/essentials --commit "$(git rev-parse HEAD)" --json workflowName,event,status,conclusion,url
```

Ponów błędne zadanie istniejącego przebiegu, jeśli to wystarcza. Nowy ręczny
przebieg Release ma kolejny numer i może utworzyć kolejne wydanie.


### Automatyzacje forka

Skrypt `scripts/release_notes.py` podaje do 12 ostatnich tematów commitów z pierwszej
linii rodziców. Gdy istnieje poprzedni tag `fork-v…-build.…`, opis obejmuje zmiany
od tego tagu i link do pełnego porównania. Dane APK i SHA-256 dodaje etap publikacji.

Na GitHubie dla tego forka wyłączono Apply Community Translations, Contribution Gate,
Issue Fields, Issue Type oraz Telegram Notify. Pliki pozostały dla zgodności z upstream.
Po migracji sprawdź `gh workflow list --all -R Nes0x/essentials`, szczególnie gdy autor
dodał lub przemianował workflow. Ustawienia aktywności nie przenoszą się z klonem.

CI najpierw używa standardowego adresu Maven Central, aby zachować tożsamość cache Gradle. Przy rozpoznanym przejściowym błędzie zależności `scripts/ci_gradle.py` przełącza na udokumentowane lustro Maven Central w Google Cloud, także dla osobnego mechanizmu pobierania Robolectric, a potem wykonuje ostatnią próbę pod pierwotnym adresem. Release i Debug korzystają z tej samej polityki i zachowują cache Gradle oraz Robolectric. Cache wewnętrznych PR jest ograniczony do ich gałęzi scalania; zewnętrzne forki mają tylko odczyt. Rzeczywiste błędy kompilacji i testów nie są ponawiane. Zasady podpisywania i publikacji pozostają bez zmian.

## Wydajność efektów wizualnych

W ustawieniach aplikacji można niezależnie wyłączyć poświatę nowych funkcji i jej animację (domyślnie obie są włączone). Wyłączenie animacji pozostawia statyczne wyróżnienie, a wyłączenie poświaty usuwa dodatkową warstwę renderowania bez zmiany dostępności funkcji i wyróżniania wyników wyszukiwania. Dotychczasowe ustawienie rozmycia obejmuje także rozmycie kart podczas otwierania menu. Wyspa przekazuje do systemu jedynie zmienione parametry rozmycia tła; wybrany promień pozostaje bez zmian. Na urządzeniu należy sprawdzić rozwijanie i zwijanie, niesymetryczne narożniki, ukrywanie, ponowne dołączenie oraz przewijanie z rozmyciem i bez.

Intensywność rozmycia aplikacji (25–100%, domyślnie 100%) skaluje rozmycie krawędzi, tła przejść i kart; rozmycie podczas przewijania pozostaje niezależne. Wyłączenie rozmycia aplikacji wyłącza także rozmycie tła przejść, zachowując przyciemnienie i geometrię nawigacji. Wyspa pomija stopniowe rozmycie pulsu przy zerowym promieniu; promień rozmycia właściwego tła nadal można regulować niezależnie. Na urządzeniu należy sprawdzić przewijanie, gest cofania oraz początek, koniec i stan spoczynkowy pulsu wyspy.

Opcjonalny lekki efekt krawędzi aplikacji zastępuje natywne rozmycie wyłącznie tam, gdzie jest już rysowany gradient krawędzi (np. górny i dolny pasek). Stopniowy efekt pulsu wyspy domyślnie używa lekkiego, miękkiego obrysu bez filtrowania całej powierzchni; dokładne stopniowe rozmycie zachowuje dotychczasowy mechanizm i można je wybrać osobno. Istniejące przełączniki i promień rozmycia tła pozostają bez zmian. Na urządzeniu należy porównać obie wersje podczas pulsowania i rozwijania wyspy; lekki efekt celowo nie jest identyczny piksel w piksel.

Profile jakości atomowo zmieniają tylko pięć ustawień jakości efektów, bez włączania lub wyłączania wtyczek wyspy, gestów, globalnego rozmycia czy rozmycia tła. Lekkie animacje zmniejszają o połowę liczbę próbek rozmycia ruchu, ograniczają gęstość cząsteczek i częstotliwość aktualizacji dekoracji wyspy. Monitorowanie rozmycia przewijania jest wstrzymywane w spoczynku dla wszystkich czterech typów przewijania. Maska poświaty ogranicza się do obszaru wyspy i nie jest tworzona, gdy poświata jest wyłączona. Na urządzeniu należy porównać przewijanie, szybkie przesunięcia, zakładki i przejścia wyspy. Protokół pomiarowy: docs/PERFORMANCE.md.

Opcjonalna adaptacyjna jakość (Android 10+) tymczasowo używa lekkich krawędzi, ogranicza rozmycie aplikacji i liczbę próbek dekoracji oraz wybiera lekki efekt stopniowy wyspy przy dużym obciążeniu termicznym. Zapisane ustawienia i rozmycie tła nie są zmieniane. Diagnostyka klatek trwa 10 sekund i mierzy tylko okno aplikacji; nie jest pomiarem FPS nakładki.

Lekkie stopniowe rozmycie zmiękcza właściwe krawędzie w sześciu ograniczonych warstwach, najmocniej u dołu, zamiast rysować ledwo widoczny zewnętrzny obrys. Intensywność (0–100%, domyślnie 85%) i zasięg (6–32 dp, domyślnie 18 dp) są niezależne od rozmycia tła i zapisywane z wyglądem wyspy. Otwarcie warstwowej karty uruchamia lekki puls; lokalny podgląd używa tego samego mechanizmu rysowania. Dokładne rozmycie i czasy powiadomień pozostają bez zmian. Porównaj podgląd i wyspę na jasnym i ciemnym tle, sprawdzając obszar aparatu.

## Migracja do v23.0-beta.1

Telefon używa versionCode 80. Także w wersji beta wymaga wyższego numeru kompilacji Nes0x i pasującego APK. Zegarek pobiera aktualizacje z osobnego repozytorium. SDK wyspy i identyfikator pakietu integracji z Taskerem pozostają bez zmian.

Elementy dostępne tylko w podsumowaniu można otwierać ręcznie. Sprawdź kolejność powiadomień z multimediami po obu stronach, rozdzielone dymki i zwijanie z włączonym oraz wyłączonym równoważeniem. Ustawienie szerokości multimediów ma pierwszeństwo przed nowym ustawieniem rozszerzonych dymków. Aktualizacje na żywo zachowują limit od 1 do 3.

Plik konfiguracji wyspy zachowuje reguły wyświetlania i czasy dla aplikacji. Oba ustawienia mogą zawierać nazwy pakietów, więc aplikacja pomija je przy wysyłaniu do publicznej galerii. Sprawdź oddzielnie import pliku i pełną kopię zapasową. Na urządzeniu sprawdź siłę i zasięg wygładzania, dokładne rozmycie oraz tryb ograniczający obciążenie przy przegrzaniu.

## Moduły aplikacji

Przytrzymaj kartę funkcji w menu, w wynikach wyszukiwania lub w grupie, aby ją ukryć albo wstrzymać jej zadania. Ta sama opcja jest dostępna na kafelkach szybkich ustawień powiązanych z funkcją. Potwierdzenie wymienia funkcje, ustawienia dostępne w wyszukiwarce i zadania objęte zmianą. Aby przywrócić funkcje lub zakładki, w sekcji Ustawienia → Moduły aplikacji wybierz **Tylko wyłączone i ukryte**. Ukrycie ulubionej funkcji zachowuje jej miejsce wśród przypiętych.

Możesz osobno wstrzymać synchronizację powiadomień, połączeń i postępów podróży oraz sterowanie dźwiękiem z zegarka. Śledzenie na telefonie nadal działa. Ukrycie zrzutów ekranu wyłącza ich wykrywanie i anuluje zaplanowane automatyczne usuwanie, także po udostępnieniu. Po wznowieniu aplikacja pominie zrzuty z okresu przerwy i nie odtworzy anulowanych zadań.

Otwórz Ustawienia → Moduły aplikacji. Dotknij nazwy kategorii, aby zobaczyć jej funkcje. Przełącznik kategorii zachowuje indywidualne wyłączenia. Włączenie funkcji przywraca wymagane funkcje nadrzędne. Trzy profile zastępują wybór funkcji i pozostawiają sekcje paska oraz reguły DIY bez zmian. Wybór jest lokalny dla urządzenia i niezależny od kopii zapasowych ustawień. Zmiana widoczności zakładki zachowuje nieznane identyfikatory zakładek. Informacje o zegarku i tapecie animowanej pojawiają się w potwierdzeniu tylko przy wyłączaniu powiązanych funkcji.

Wiersz „Profil funkcji” pokazuje pasujący profil lub własny wybór. Rozwiń go, by zmienić profil. W każdej kategorii powiązane funkcje są pogrupowane pod funkcją nadrzędną. Przy ukrytej funkcji sprawdzisz, co jeszcze trzeba przywrócić. Przywrócenie widoczności jednej pozycji działa od razu. Zmiany obejmujące inne funkcje lub działanie w tle wymagają potwierdzenia. Aktywność w tle sprawdzisz na dole ekranu.

Wstrzymanie DIY blokuje nowe uruchomienia reguł. Tryby mogą nadal potrzebować komponentów automatyzacji. Można wstrzymać synchronizację danych telefonu i kalendarza z zegarkiem, tryb kieszonkowy, dynamiczne ikony paska stanu, powiadomienie o baterii, utrzymywanie słabego połączenia Wi-Fi i codzienną tapetę. Tapeta animowana może nadal potrzebować pobierania obrazów, a latarka czujnika zbliżeniowego. Pozostałe przełączniki sterują widocznością. Wprowadzone zmiany systemowe, zabezpieczenia, polecenia zegarka, dostawcy wyspy i kopie zapasowe mogą pozostać aktywne.

Ekran aktywności w tle pokazuje zarejestrowane komponenty i zaplanowane zadania. Nie mierzy użycia procesora. Na urządzeniu sprawdź wstrzymanie, ponowne uruchomienie procesu i wznowienie z zapisanymi regułami, aktywnymi trybami, latarką i tapetą animowaną. Sprawdź powrót skrótów i ulubionych oraz brak kolejnych zaplanowanych synchronizacji wstrzymanego kalendarza.

Nowości modułów są zapisywane lokalnie, niezależnie od dostępności funkcji. Istotne zmiany dodawaj do `ModuleNews.entries` z niepowtarzalnym identyfikatorem i opisem PL/EN; nie używaj ponownie identyfikatorów. Nieprzeczytane wpisy pozostają po pominięciu aktualizacji, aż użytkownik oznaczy je jako przeczytane. Pierwszy katalog opisuje ostatnie ulepszenia wstrzymywania działania, również na nowych instalacjach. Czytanie nowości nie zmienia wykluczeń ani nie uruchamia usług. `ModuleNewsTest` sprawdza oznaczanie wpisów i rzeczywistą dostępność.
