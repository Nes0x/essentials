# Nes0x/essentials

[English](AGENTS.md) · [Polski](AGENTS.pl.md)

Przed zmianami przeczytaj [przewodnik forka](docs/FORK.pl.md). Opis architektury i reguły
wysyłania zmian do oryginału znajdziesz w [Development Guide](docs/DEVELOPMENT_GUIDE.md).

## Początek sesji

1. Sprawdź `git status -sb`, `git remote -v` i `git log -3 --oneline`. Lokalna gałąź
   robocza może nazywać się `work`. Zachowaj zastane zmiany użytkownika.
2. Ustal, czy zadanie dotyczy forka, czy wkładu do upstream. Dla forka celem jest
   `Nes0x/essentials:main`. Aktualizacje bierz z opublikowanych wydań, także beta.
3. Znajdź odpowiedni wiersz w mapie zmian i przeczytaj wskazane testy. Przy zmianie
   kontraktu SDK sprawdź też zgodność ze starszym klientem i TaskerIsland.

## Praca i weryfikacja

- Oddziel migrację upstream od zmian funkcjonalnych i porządków. Ogranicz formatowanie
  do edytowanego fragmentu. Zachowuj historię scalania wydań.
- Polskie teksty zapisuj w `values-pl`. Katalog `values-pl-rPL` dziedziczy po nim.
- Zawsze uruchom `python3 scripts/check_fork.py` i `git diff --check` (także dla zmian w indeksie); przejrzyj nowe pliki. Przy zmianach zasobów/tłumaczeń uruchom `python3 scripts/validate_strings.py --strict`. Sama dokumentacja nie wymaga Gradle.
- Przy zmianach kodu uruchamiaj lokalnie testy zmienionego obszaru lub kompilację odpowiedniego modułu, gdy pomaga to w diagnostyce, szczególnie przy ryzykownej logice, SDK/ABI lub regresjach. Korzystaj z istniejącego środowiska i cache; nie uruchamiaj rutynowo pełnego zestawu testów ani budowania APK tylko po to, by powtórzyć CI.
- GitHub Actions jest domyślną końcową weryfikacją: przekaż zmiany w PR i sprawdź istniejące przebiegi dla dokładnego SHA gałęzi PR. Przed scaleniem wymagaj sukcesu właściwych kontroli CI; napraw błędy, a przy braku wymaganej kontroli użyj CI w trybie build-only lub równoważnej kontroli lokalnej. Nie duplikuj przebiegów. Nie deklaruj zaliczenia niewykonanych kontroli.
- Pełne lokalne kompilacje/testy, benchmarki offline, przygotowanie środowiska oraz testy urządzenia/emulatora wykonuj w razie potrzeby (np. diagnostyka błędu, zmiana środowiska, jawne polecenie). Nie pomijaj kontroli kompatybilności ani warunków wydania; raportuj osobno wyniki lokalne, CI i urządzenia.
- Push na `main` nie publikuje APK. Sprawdź istniejące przebiegi dla SHA przed ręcznym uruchomieniem Actions. Nie duplikuj kompilacji.
- Gdy zmieniasz zachowanie forka, zaktualizuj właściwy wiersz w przewodniku.
  Bieżące SHA, stan zadań i historię ustalaj z Git, Issues i Actions.

- Nowe commity i opisy wydań po angielsku (Conventional Commits). Publikacja wyłącznie po zgodzie właściciela; domyślny tryb build nie publikuje APK. Zachowuj klucze podpisujące i historię Git. Zobacz docs/RELEASING.md.

- Przy nowym lub nieaktualnym środowisku Codex skorzystaj z [instrukcji środowiska](docs/CODEX_ENVIRONMENT.md). Dla forka stosuj zasady weryfikacji powyżej; dla zmian wysyłanych do upstream obowiązują też jego instrukcje. Używaj `bash scripts/verify.sh` tylko we właściwym trybie. Wykorzystuj przygotowane zależności; nie czyść cache Gradle bez powodu.

- Stosuj [wspólne standardy ekosystemu](docs/ECOSYSTEM_STANDARDS.md). PR do main uruchamia Android CI & Release APK bez publikacji.
