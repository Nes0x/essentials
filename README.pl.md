# Essentials — fork Nes0x

[English](README.md) · [Polski](README.pl.md)

[Pobierz APK](https://github.com/Nes0x/essentials/releases) · [Strona projektów (EN / PL)](https://nes0x.github.io/EssentialsProjects/#projects) · [Zgłoszenia](https://github.com/Nes0x/essentials/issues) · [Oryginalny projekt](https://github.com/sameerasw/essentials)

Niezależny fork **Essentials**, aplikacji Sameery Sandakeluma zawierającej narzędzia, modyfikacje i obejścia ograniczeń dla Pixeli i innych urządzeń z Androidem. Fork skupia się na rozbudowie wyspy **Island** wokół aparatu, obsłudze powiadomień, integracji z automatyzacją oraz polskiej lokalizacji.

Zachowuje funkcje oryginalnej aplikacji. Poniższe zestawienie dotyczy zmian forka, a nie funkcji stworzonych przez autora oryginału.

## Co zmienia ten fork?

| Obszar | Zmiany |
| --- | --- |
| Reguły wyświetlania wyspy | Sterowanie automatycznym wyświetlaniem zależnie od trybu ekranu, grupy elementu, aplikacji źródłowej i aplikacji na ekranie. Tryby: standardowy, rozwinięcie, jedna linia, same ikony i ukrycie. Wyjątki od domyślnego ukrywania w poziomie, pełnym ekranie i aplikacji źródłowej. Podgląd zachowania i wybór położenia ikon powiadomień: na wyspie lub w dodatkowym dymku. |
| Powiadomienia | Opcjonalne grupowanie rozmów, stabilniejsze ikony, udoskonalona kolejka, pomijanie ponownego wyświetlenia już pokazanych aktywnych powiadomień, lepsze rozpoznawanie ponownych publikacji i edycji wiadomości oraz opcjonalny panel powiadomień otwierany przytrzymaniem ikony. Ukrycie rozwiniętego powiadomienia w aplikacji źródłowej zamyka je zamiast zastępować innym powiadomieniem z kolejki. Przy automatycznym przejściu kolejka stosuje tryb wyświetlania kolejnego powiadomienia. |
| Czas wyświetlania | Wstrzymanie odliczania przy dotyku, indywidualny czas wyskakujących powiadomień dla aplikacji (2–60 sekund), powrót do wartości globalnej i osobny czas kodów OTP. Wyspa pozostaje rozwinięta podczas pisania szybkiej odpowiedzi. |
| Dymki Androida | Wyświetlanie dymków, pomijanie aktualnie otwartych/ukrywanych powiadomień dymkowych lub pozostawianie pozostałych dymków wyłącznie w centrum powiadomień wyspy po odblokowaniu. |
| Zegar i nagrywanie ekranu | Lepsze rozpoznawanie minutników i stoperów, również obsługiwanych niestandardowych powiadomień zegara; wykrywanie sesji nagrywania ekranu i możliwość ich uwzględnienia w minutnikach wyspy. |
| Wbudowane źródła Island | Stabilniejsze odczyty latarki i informacje o jej stanie, obsługa stanów kalendarza i nawigacji, poprawki multimediów, minutników, widoków wyspy, Live Updates i wyszukiwania. |
| Zewnętrzni dostawcy | Opcjonalny czas rozwinięcia elementu, akcja po upływie czasu i akcja odrzucenia w SDK Island, przydatne w osobnym dodatku do Taskera. Stabilniejsza obsługa rozwiniętych widoków dostawców. |
| Ikony paska stanu | Przełącznik widoczności IMS dostępny tylko na Motorolach, działający jak pozostałe przełączniki ikon, bez wyłączania IMS ani VoLTE. |
| Aktualizacje | Aplikacja proponuje nowsze zgodne kompilacje forka, a najnowszą wersję oryginału pokazuje osobno, informacyjnie. |
| Polski język | Rozbudowane tłumaczenia, poprawki odmiany, formatowania i wyszukiwania; jeden główny katalog polskich zasobów. |
| Utrzymanie | Własny proces publikacji podpisanego APK z angielskimi opisami wydań na podstawie zatwierdzonych PR-ów, gałęzie przeglądu wydań upstreamu, walidacja tłumaczeń i preferencji, testy jednostkowe oraz zgłoszenia dotyczące forka. |

Szczegóły działania i przykłady: [przewodnik Island (EN)](docs/ISLAND_FORK.md). Efekty wizualne i moduły aplikacji: [przewodnik forka (EN)](docs/FORK.md).

## Instalacja

- Pobierz podpisany APK z [wydań tego forka](https://github.com/Nes0x/essentials/releases). Lista obejmuje wersje testowe; aby otrzymywać je w aplikacji, włącz sprawdzanie dostępności wersji testowych.
- Minimalna wersja aplikacji to Android 8.0 (API 26). Poszczególne funkcje mogą wymagać nowszego Androida, zgodnego sprzętu lub dodatkowych uprawnień. Wersję źródłową znajdziesz w [konfiguracji](app/build.gradle.kts). Wydania forka mają osobne numery kompilacji.
- Nazwa pakietu nadal brzmi `com.sameerasw.essentials`. Aktualizacja w miejscu wymaga zgodnego podpisu i odpowiedniego versionCode. Przy przejściu z oryginału lub kompilacji podpisanej innym kluczem najpierw wyeksportuj ustawienia, a w razie potrzeby odinstaluj starą aplikację i zainstaluj fork. Odinstalowanie może usunąć dane. Po odtworzeniu sprawdź ustawienia i uprawnienia.
- Instaluj wyłącznie zaufany APK. Porównaj SHA-256 z wartością w załączonym pliku `SHA256SUMS.txt`. Android może ograniczać dostęp aplikacji spoza sklepu do usług dostępności i powiadomień. Zapoznaj się z ostrzeżeniami i przyznaj jedynie potrzebne uprawnienia. Nie wyłączaj zabezpieczeń bez potrzeby.
- Włącz Island i przyznaj wymagany dostęp do ułatwień dostępu. Powiadomienia, kalendarz i funkcje uprzywilejowane wymagają właściwych im uprawnień.

### Aktualizowanie forka

Ustawienia pokazują osobno zainstalowaną kompilację forka i najnowszą wersję oryginalnego Essentials. Aktualizator proponuje nowszą opublikowaną kompilację forka z odpowiadającym jej APK. Wersja oryginału jest wyłącznie informacyjna. Kompilacje lokalne bez numeru kompilacji forka nie otrzymują propozycji automatycznej aktualizacji. Oba źródła uwzględniają ustawienie sprawdzania wersji testowych.

## Island i Tasker

Otwórz **Island** w Essentials, skonfiguruj źródła, następnie skorzystaj z reguł wyświetlania i opcji **Sprawdź zachowanie**. W ustawieniach powiadomień znajdziesz czas wyświetlania, grupowanie rozmów i obsługę dymków. W opcjach centrum powiadomień włącz opcjonalny panel powiadomień, aby przeglądać listę po przytrzymaniu ikony. W regule samych ikon wybierz **Zawsze na wyspie**, jeśli wolisz małą wyspę zamiast dodatkowego dymka.

[Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) to osobny dodatek do publikowania własnej zawartości Island z automatyzacji. Zainstaluj go oddzielnie, zatwierdź dostawcę w aplikacjach Island i skorzystaj z jego README. Nie jest częścią APK Essentials i nie należy go mylić z ogólnym API sterowania Essentials. Elementy dostawcy mogą pozostać widoczne po otwarciu dodatku; nadal obowiązują ustawienia ekranu i własne reguły.

## Funkcje oryginalnej aplikacji

Fork zachowuje narzędzia upstreamu dotyczące wyświetlacza, paska stanu, kafelków szybkich ustawień, baterii, dźwięku, sieci, sterowania urządzeniem, automatyzacji i innych modyfikacji Androida. Zależnie od funkcji potrzebne są zwykłe uprawnienia, Shizuku lub root. [Wiki oryginału](https://github.com/sameerasw/essentials/wiki) opisuje funkcje bazowe i [wymagania](https://github.com/sameerasw/essentials/wiki/Installation#system-requirements); zachowanie zmienione w forku opisano tutaj.

## Zrzuty ekranu

Poniższe obrazy przedstawiają oryginalne Essentials, a nie gwarantowany aktualny wygląd forka.

<p align="center">
<img width="32%" alt="Upstream Essentials screenshot 1" src="https://github.com/user-attachments/assets/d57ae349-b2f1-45a6-bd37-df17c7fbcbeb" />
<img width="32%" alt="Upstream Essentials screenshot 2" src="https://github.com/user-attachments/assets/3352826c-6bac-4f7a-b521-8d93e7f69da3" />
<img width="32%" alt="Upstream Essentials screenshot 3" src="https://github.com/user-attachments/assets/34b9d52b-4c8-9a71-4f167fdf88d2" />
</p>


## Dokumentacja i rozwój

Zacznij od [spisu dokumentacji (EN)](docs/README.md). [Instrukcje kompilacji (EN)](docs/DEVELOPMENT_GUIDE.md#environment-setup). Błędy forka zgłaszaj w [Issues](https://github.com/Nes0x/essentials/issues). Zasady udziału: [Współtworzenie (EN)](CONTRIBUTING.md).

## O forku i tworzeniu z pomocą AI

Początkowo rozwijałem ten fork na własny użytek. Zmiany w forku powstawały z pomocą agentów programistycznych AI, m.in. Codex i GitHub Copilot, ponieważ chciałem nauczyć się, jak działają tacy agenci, jak z nimi współpracować oraz jak przy ich pomocy rozwijać i ulepszać aplikacje na Androida. To, co zaczęło się jako prywatny projekt edukacyjny, uznałem za potencjalnie przydatne także dla innych, dlatego postanowiłem go udostępnić publicznie.

W podobny sposób powstał mój drugi projekt, [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration). Zachęcam do przesyłania opinii, zgłoszeń błędów i propozycji przez [GitHub Issues](https://github.com/Nes0x/essentials/issues).

Informacja ta dotyczy moich zmian w forku, a nie procesu tworzenia oryginalnej aplikacji Essentials.

## Autorzy i licencja

Essentials stworzył [Sameera Sandakelum (sameerasw)](https://github.com/sameerasw) wraz ze [współtwórcami](https://github.com/sameerasw/essentials/graphs/contributors). Społeczność, materiały, aplikacja WearOS i podziękowania znajdują się w [oryginalnym repozytorium](https://github.com/sameerasw/essentials). Niezależny fork utrzymuje [Nes0x](https://github.com/Nes0x).

[Licencja MIT](LICENSE), z zachowaniem praw autorskich oryginału.
