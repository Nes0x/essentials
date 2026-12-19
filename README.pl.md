# Essentials od Nes0x

[English](README.md) · **Polski**

To moja wersja [Essentials stworzonego przez Sameerę Sandakeluma](https://github.com/sameerasw/essentials). Najwięcej zmieniam na wyspie, czyli w małym obszarze przy aparacie. Możesz ustawić, które powiadomienia mają się rozwijać, które zostaną jako ikony i jak długo będą widoczne.

[Strona projektu i przykłady](https://nes0x.github.io/EssentialsProjects/?lang=pl#projects)

## Co zmienia ten fork?

- **Wybierasz, co się rozwija.** Wiadomości z komunikatora mogą zostać jako ikony, inna aplikacja może pokazywać jedną linię, a na pełnym ekranie możesz ukrywać powiadomienia. Wejdź w **Wyspa → Reguły wyświetlania** i użyj opcji **Sprawdź zachowanie**.
- **Masz czas na przeczytanie wiadomości.** Możesz ustawić osobny czas wyświetlania dla każdej aplikacji. Jeśli włączysz panel powiadomień, otworzysz go przytrzymaniem ikony.
- **Czytasz bez opuszczania wyspy.** Panel pokazuje podgląd tekstu i dostępnych zdjęć, a szczegóły rozwija na miejscu. Nadal możesz usunąć pojedyncze powiadomienie lub wyczyścić wszystkie możliwe do usunięcia.
- **Łatwiej znaleźć ustawienia po polsku.** Poprawiłem nazwy, opisy i hasła wyszukiwania.
- **Komunikaty pod ikonami.** Pomoc jest pod znakiem zapytania. Ostrzeżenia i błędy mają własne ikony, a tekst nie powtarza się pod ustawieniem.

Dopracowuję też istniejące funkcje, np. latarkę i minutniki. Narzędzia z oryginału nadal są w aplikacji. Więcej znajdziesz w [przewodniku po wyspie (EN)](docs/ISLAND_FORK.md) i [wiki oryginalnego Essentials](https://github.com/sameerasw/essentials/wiki).

## Co nowego w wersji 23?

[Pełna lista zmian od 22.1, Build 75 (EN)](docs/releases/23.0.md).

### Z oryginalnego Essentials

- Nowe Podsumowanie z wyszukiwarką aplikacji i kartami na żywo.
- Galeria ustawień, nowy odtwarzacz i wspólny podgląd kilku minutników.
- Więcej akcji w DIY, które możesz uruchamiać z Taskera lub MacroDroida.

### Moje zmiany w forku

- **Czytelniejsze moduły.** Kafelki mają większe ikony i krótsze opisy. Przed ukryciem funkcji zobaczysz, które zadania w tle mogą się zatrzymać. Ustawienia zostaną. [Ustawienia modułów (EN)](docs/FORK.md#optional-modules)
- **Mniej powtarzania reguł.** Jedna reguła wyspy może obejmować kilka aplikacji, rodzajów elementów lub trybów ekranu. [Reguły wyświetlania (EN)](https://github.com/Nes0x/essentials/pull/54)
- **Powiadomienia zachowują się bardziej przewidywalnie.** Poprawiłem obsługę edytowanych wiadomości. Powiadomienie z kolejki ustawione jako ikona albo krótki podgląd nie przejmuje już rozwiniętej karty poprzedniej wiadomości. [Edycje wiadomości (EN)](https://github.com/Nes0x/essentials/pull/60) · [Kolejka (EN)](https://github.com/Nes0x/essentials/pull/67)
- **Więcej kontroli nad efektami.** Możesz wybrać profil wydajności albo samodzielnie ustawić rozmycie, animacje i podświetlenie obrysu. W Brief nadal ustawisz zegar i datę w dwóch wierszach. Na Motoroli możesz ukryć ikonę IMS/VoLTE bez wyłączania samej usługi. [Efekty (EN)](https://github.com/Nes0x/essentials/pull/52) · [Ikona na Motoroli (EN)](https://github.com/Nes0x/essentials/pull/64)
- **Czytelniejsze nowości.** Po aktualizacji zobaczysz osobno zmiany z oryginalnego Essentials i zmiany w tym forku.

## Instalacja

1. Zainstaluj podpisany APK wersji Nes0x. Aplikacja działa od Androida 8, ale niektóre funkcje potrzebują nowszego systemu lub dodatkowych uprawnień.
2. Jeśli masz już ten fork, zwykle możesz go zaktualizować bez utraty ustawień. Jeśli przechodzisz z oryginału albo wersji podpisanej innym kluczem, **najpierw wyeksportuj ustawienia**. Android może wymagać odinstalowania starej aplikacji, co może usunąć jej dane.
3. Otwórz Essentials, włącz **Wyspę** i przyznaj uprawnienia potrzebne do wybranych funkcji.

Opis działania opcji znajdziesz pod jej nazwą. Stuknij ikonę, żeby wyświetlić komunikat techniczny lub ostrzeżenie, np. o braku dostępu do kalendarza.

### Aktualizowanie forka

W samej aplikacji dostaniesz aktualizacje forka. Numer najnowszej wersji oryginału jest wyświetlany osobno, dla informacji. [Szczegóły instalacji i wymagania (EN)](https://github.com/sameerasw/essentials/wiki/Installation#system-requirements)

## Wyspa i Tasker

Chcesz pokazać na wyspie własne informacje, np. procent baterii z Taskera? Zainstaluj osobno [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) i włącz dodatek w **Wyspa → Aplikacje na wyspie**. Jeśli kwadratowe karty wyświetlają się na całą szerokość, sprawdź **Wyspa → Podsumowanie → Sekcje → Edytuj**. Ustawienie dotyczy wszystkich kart dodatku. Dodaj dwie kwadratowe karty z różnymi ID, żeby zobaczyć je obok siebie.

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
