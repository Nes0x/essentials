# Essentials od Nes0x

[English](README.md) · **Polski**

To moja wersja [Essentials stworzonego przez Sameerę Sandakeluma](https://github.com/sameerasw/essentials). Najwięcej zmieniam na wyspie, czyli w małym obszarze przy aparacie. Możesz ustawić, które powiadomienia mają się rozwijać, które zostaną jako ikony i jak długo będą widoczne.

[Pobierz stabilne APK](https://github.com/Nes0x/essentials/releases/latest) · [Strona projektu i przykłady](https://nes0x.github.io/EssentialsProjects/?lang=pl#projects)

## Co zmienia ten fork?

- **Wybierasz, co się rozwija.** Wiadomości z komunikatora mogą zostać jako ikony, inna aplikacja może pokazywać jedną linię, a na pełnym ekranie możesz ukrywać powiadomienia. Wejdź w **Island → Reguły wyświetlania** i użyj opcji **Sprawdź zachowanie**.
- **Masz czas na przeczytanie wiadomości.** Możesz ustawić osobny czas wyświetlania dla każdej aplikacji. Jeśli włączysz panel powiadomień, otworzysz go przytrzymaniem ikony.
- **Czytasz bez opuszczania wyspy.** Panel pokazuje podgląd tekstu i dostępnych zdjęć, a szczegóły rozwija na miejscu. Nadal możesz usunąć pojedyncze powiadomienie lub wyczyścić wszystkie możliwe do usunięcia.
- **Łatwiej znaleźć ustawienia po polsku.** Poprawiłem nazwy, opisy i hasła wyszukiwania.
- **Komunikaty pod ikonami.** Pomoc jest pod znakiem zapytania. Ostrzeżenia i błędy mają własne ikony, a tekst nie powtarza się pod ustawieniem.

Dopracowuję też istniejące funkcje, np. latarkę i minutniki. Narzędzia z oryginału nadal są w aplikacji. Więcej znajdziesz w [przewodniku po wyspie (EN)](docs/ISLAND_FORK.md) i [wiki oryginalnego Essentials](https://github.com/sameerasw/essentials/wiki).

## Co nadejdzie w wersji 23?

Kod forka bazuje już na **23.0-beta.4**. Stabilne wydanie do pobrania to nadal **22.1, Build 75**. Poniżej są zmiany obecne w kodzie, a nie obiecana data ani ostateczna lista funkcji stabilnej wersji.

### Zmiany Sameery i współtwórców Essentials

- Galeria społeczności do udostępniania ustawień, wyszukiwanie aplikacji w Brief i możliwość rozdzielenia dymków po obu stronach aparatu.
- Nowy wygląd odtwarzacza, wybór widocznych przycisków i opcja automatycznego rozwijania powiadomień z wybranych aplikacji.
- Uruchamianie akcji DIY z Taskera lub MacroDroida. To funkcja Essentials i nie wymaga mojego osobnego dodatku.
- Brief ma nowy wygląd, konfigurowalne sekcje i karty dodatków. Aplikacje wyspy mogą filtrować alerty o urządzeniach, pozostawiać Brief rozwinięty i pokazywać minutnik po uruchomieniu.
- Beta 4 poprawia animacje dymków i karuzeli, dodaje akcje Bluetooth do DIY oraz obsługę kart Brief rysowanych przez zgodne dodatki. Tasker Island Integration nadal jest osobnym dodatkiem.
- W becie są też poprawki uruchamiania i wydajności oraz instalowanie obsługiwanych aplikacji przez Google Play.

W becie 4 zmienione ustawienia są wyróżnione. W menu modułów znajdziesz też listę nowości, dopóki nie oznaczysz jej jako przeczytanej.

[Opisy oryginalnych wersji: beta 1](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.1) · [beta 2](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.2) · [beta 3](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.3) · [beta 4](https://github.com/sameerasw/essentials/releases/tag/v23.0-beta.4)

### Moje zmiany w forku

- **Mniej rzeczy w menu.** Nieużywane funkcje możesz ukrywać, część także przez przytrzymanie kafelka. Wybrane funkcje, np. automatyczne sprzątanie zrzutów, wstrzymują też pracę w tle, zachowując ustawienia. [Zmiany modułów (EN)](https://github.com/Nes0x/essentials/pull/59)
- **Mniej powtarzania reguł.** Jedna reguła wyspy może obejmować kilka aplikacji, rodzajów elementów lub trybów ekranu. [Reguły wyświetlania (EN)](https://github.com/Nes0x/essentials/pull/54)
- **Powiadomienia zachowują się bardziej przewidywalnie.** Poprawiłem obsługę edytowanych wiadomości. Powiadomienie z kolejki ustawione jako ikona albo krótki podgląd nie przejmuje już rozwiniętej karty poprzedniej wiadomości. [Edycje wiadomości (EN)](https://github.com/Nes0x/essentials/pull/60) · [Kolejka (EN)](https://github.com/Nes0x/essentials/pull/67)
- **Więcej kontroli nad efektami.** Możesz wybrać profil wydajności albo samodzielnie ustawić rozmycie, animacje i podświetlenie obrysu. W Brief nadal ustawisz zegar i datę w dwóch wierszach. Na Motoroli możesz ukryć ikonę IMS/VoLTE bez wyłączania samej usługi. [Efekty (EN)](https://github.com/Nes0x/essentials/pull/52) · [Ikona na Motoroli (EN)](https://github.com/Nes0x/essentials/pull/64)

## Instalacja

1. Pobierz [podpisany APK](https://github.com/Nes0x/essentials/releases/latest). Aplikacja działa od Androida 8, ale niektóre funkcje potrzebują nowszego systemu lub dodatkowych uprawnień.
2. Jeśli masz już ten fork, zwykle możesz go zaktualizować bez utraty ustawień. Jeśli przechodzisz z oryginału albo wersji podpisanej innym kluczem, **najpierw wyeksportuj ustawienia**. Android może wymagać odinstalowania starej aplikacji, co może usunąć jej dane.
3. Otwórz Essentials, włącz **Island** i przyznaj uprawnienia potrzebne do wybranych funkcji.

Opis działania opcji znajdziesz pod jej nazwą. Stuknij ikonę, żeby wyświetlić komunikat techniczny lub ostrzeżenie, np. o braku dostępu do kalendarza.

### Aktualizowanie forka

W samej aplikacji dostaniesz aktualizacje forka. Numer najnowszej wersji oryginału jest wyświetlany osobno, dla informacji. [Szczegóły instalacji i wymagania (EN)](https://github.com/sameerasw/essentials/wiki/Installation#system-requirements)

Opisy ustawień, ostrzeżenia i błędy otworzysz ikoną obok funkcji. Wybrane wartości nadal są widoczne.

## Island i Tasker

Chcesz pokazać na wyspie własne informacje, np. procent baterii z Taskera? Zainstaluj osobno [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) i włącz dodatek w **Island → Island apps**.

## Zrzuty ekranu

Zrzuty z oryginalnego Essentials:

<p align="center">
<img width="32%" alt="Upstream Essentials screenshot 1" src="https://github.com/user-attachments/assets/d57ae349-b2f1-45a6-bd37-df17c7fbcbeb" />
<img width="32%" alt="Upstream Essentials screenshot 2" src="https://github.com/user-attachments/assets/3352826c-6bac-4f7a-b521-8d93e7f69da3" />
<img width="32%" alt="Upstream Essentials screenshot 3" src="https://github.com/user-attachments/assets/34b9d52b-4c8-9a71-4f167fdf88d2" />
</p>

## O forku i tworzeniu z pomocą AI

Zacząłem rozwijać ten fork na własnym telefonie. Przy swoich zmianach korzystam z Codexa i GitHub Copilota, bo chciałem się nauczyć z nimi pracować. Oryginalne Essentials stworzył [Sameera Sandakelum](https://github.com/sameerasw) ze [współtwórcami](https://github.com/sameerasw/essentials/graphs/contributors).

[Zgłoś błąd forka](https://github.com/Nes0x/essentials/issues) · [Dokumentacja (EN)](docs/README.md) · [Kompilacja i rozwój (EN)](docs/DEVELOPMENT_GUIDE.md) · [Licencja MIT](LICENSE) · [Testy PR-ów i kompilacja (EN)](docs/RELEASING.md#pr-readiness-and-build)
