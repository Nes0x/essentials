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
- Uruchom `python3 scripts/check_fork.py`, odpowiednie kontrole z przewodnika oraz `git diff --check`. Przejrzyj
  także nowe pliki i zmiany w indeksie. W podsumowaniu oddziel wykonane testy
  od kontroli wymagających urządzenia lub runnera.
- Push na `main` nie publikuje APK. Sprawdź istniejące przebiegi dla SHA przed ręcznym uruchomieniem Actions. Nie duplikuj kompilacji.
- Gdy zmieniasz zachowanie forka, zaktualizuj właściwy wiersz w przewodniku.
  Bieżące SHA, stan zadań i historię ustalaj z Git, Issues i Actions.

- Nowe commity i opisy wydań po angielsku (Conventional Commits). Publikacja wyłącznie po zgodzie właściciela; domyślny tryb build nie publikuje APK. Zachowuj klucze podpisujące i historię Git. Zobacz docs/RELEASING.md.

- Przy nowym lub nieaktualnym środowisku Codex skorzystaj z [instrukcji środowiska](docs/CODEX_ENVIRONMENT.md). Używaj `bash scripts/verify.sh` z właściwym trybem, zachowując obowiązkowe kontrole. Wykorzystuj przygotowane zależności; nie czyść cache Gradle bez powodu.
