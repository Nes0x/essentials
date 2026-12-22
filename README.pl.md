# Essentials od Nes0x

[English](README.md) · **Polski**

To moja wersja [Essentials stworzonego przez Sameerę Sandakeluma](https://github.com/sameerasw/essentials). Wyspa to obszar obok aparatu. Pokazuje powiadomienia, minutniki i odtwarzacz bez otwierania innej aplikacji.

[Strona projektu i przykłady](https://nes0x.github.io/EssentialsProjects/?lang=pl)

## Instalacja

1. Zainstaluj podpisany APK wersji Nes0x. Potrzebujesz Androida 8 lub nowszego. Niektóre funkcje wymagają nowszej wersji systemu albo dodatkowych uprawnień.
2. Otwórz Essentials, włącz **Wyspę** i przyznaj dostęp potrzebny do funkcji, z których chcesz korzystać.
3. Wybierz **Wyspa → Widoczność i podglądy → Reguły wyświetlania**. Otwórz osobno **Co**, **Kiedy** i **Jak**. Wybierz źródło, warunki i wygląd. Dla dodatków takich jak Tasker Island Integration możesz podać dokładne ID elementu. Wybierz **Podsumuj** przed zapisem. Na liście reguł otwórz **Sprawdź reguły**, aby zobaczyć wynik dla wybranego obrotu i trybu ekranu. Każda dziedziczona opcja powiadomień pochodzi z pierwszej pasującej reguły, która ją ustawia, lub z ustawień wyspy.

### Aktualizowanie forka

Jeśli masz już podpisaną wersję Nes0x, zaktualizuj aplikację w Essentials. Ustawienia zwykle zostaną. **Zrób kopię ustawień przed przejściem z oryginalnego Essentials lub innej wersji:** Android może wymagać odinstalowania aplikacji podpisanej innym kluczem.

Jeśli Essentials zamyka się przy uruchamianiu, zainstaluj nowszy podpisany APK Nes0x bez odinstalowywania aplikacji i czyszczenia danych. Jeśli używasz gestów Wyspy, po aktualizacji sprawdź, czy w ustawieniach ułatwień dostępu jest włączona usługa Essentials.

## Co zmienia ten fork?

- Wybierasz, które powiadomienia trafiają na wyspę, jak wyglądają i jak długo zostają. Rozwiń wpis w panelu podręcznym, aby zobaczyć załączniki, odpowiedzieć lub użyć akcji aplikacji. Przesuń wpis w bok, aby usunąć powiadomienie, jeśli aplikacja na to pozwala. Po odrzuceniu ostatniego powiadomienia z grupy jej nagłówek nie jest pokazywany jako osobne powiadomienie.
- W **Modułach aplikacji** ukryjesz narzędzia, których nie używasz. Tam, gdzie jest taka opcja, możesz też wstrzymać ich działanie w tle bez utraty ustawień.
- Polskie nazwy są prostsze. Małe ikony przy ustawieniach pokazują dodatkowe informacje i podpowiedzi.

### Gdzie znaleźć ustawienia wyspy

- W **Powiadomieniach** wybierzesz aplikacje, panele, gesty i zasady prywatności na ekranie blokady. Motyw kurtyny Essentials znajdziesz w sekcji **Panele powiadomień i gesty**. W sekcji **Czas wyświetlania** ustawisz czas podglądu, pauzę przy dotyku i wyjątki dla aplikacji.
- W sekcji **Położenie i rozmiar** dostosujesz wyspę do wycięcia aparatu i ustawisz dymki. W sekcji **Wygląd** wybierzesz kolory i efekty. Włącz przezroczystość, aby dostosować stopniowe rozmycie.
- **Minutniki i stopery** obejmują też nagrywanie ekranu. Aby zmienić opcje źródła, dotknij koła zębatego obok włączonego przełącznika. Wyłączenie funkcji zachowuje jej ustawienia.

Włącz **Powiadomienia → Wskaźnik odtwarzania** i zezwól na dostęp do powiadomień oraz wyświetlanie nad aplikacjami. Shizuku nie jest potrzebne. Baner pod wyspą pokazuje tytuł i wykonawcę oraz tę samą okładkę lub ikonę i kolor akcentu co kapsułka muzyczna. Stuknięcie przechodzi do następnego utworu bez otwierania aplikacji. Jeśli odtwarzacz nie obsługuje tej akcji, baner nie reaguje na stuknięcia. Opcjonalny przycisk pauzy działa niezależnie. Podgląd wierszowy wyspy ma osobne ustawienia.

## Panele powiadomień i gesty

W jednym miejscu ustawisz sposób otwierania i opcje każdego z paneli.

W sekcji **Wyspa → Powiadomienia → Panele powiadomień i gesty** wybierz, który panel otworzy się po przytrzymaniu powiadomienia. Możesz wyłączyć otwieranie po przytrzymaniu lub przywrócić ustawienia domyślne. Dotknięcie i przesunięcie w bok działają jak zwykle. Stuknij **Wyczyść wszystko**, aby usunąć powiadomienia, które można zamknąć. Nie musisz przytrzymywać przycisku. Strefa przeciągania może obejmować lewą lub prawą połowę paska stanu albo całą jego szerokość. Możesz też zacząć gest na ikonach powiadomień wyspy po wybranej stronie. W trybie automatycznym w poziomie przeciągnij od góry, aby odsłonić pasek Androida. Gdy pasek jest widoczny, przeciągnij po wybranej stronie, aby otworzyć swój panel. Możesz też zacząć od razu tuż pod paskiem. Możesz też wybrać ten sam punkt startu w pionie i poziomie. Wybierz **Lewą połowę** lub **Prawą połowę**, a potem dopasuj szerokość suwakiem. Reszta paska nadal otwiera panel Androida. **Pokaż strefę gestu** na chwilę podświetla miejsce gestu, z pominięciem przycisków wyspy.

Panel podręczny rozwija się i zwija jak wyspa. Po wyłączeniu animacji w Androidzie otwiera się i zamyka od razu. W Panelu podręcznym stuknij wpis, aby rozwinąć lub zwinąć szczegóły. Stuknij ikonę, aby otworzyć aplikację źródłową. Przesuń wpis w bok, aby go usunąć, jeśli aplikacja na to pozwala. Panel Essentials uwzględnia ustawienia rozwijania po stuknięciu i cofania usunięcia.

Gest od góry otwiera wybrany panel, nawet jeśli przytrzymaniu przypiszesz inną akcję. Jeśli wybierzesz panel Androida, gest obsługuje system. W obu panelach aplikacji szczegóły pozostają otwarte, gdy podczas oglądania filmu znika pasek stanu. Panel zamkniesz gestem Wstecz, zmianą aplikacji, obrotem między pionem a poziomem lub zablokowaniem ekranu.

### Ikony grup i nowe wiadomości

W **Regułach wyświetlania** wybierz aplikację lub dopasuj tytuł albo treść. Wybierz ikonę grupy i zdecyduj, czy po nadejściu wiadomości mają pulsować ikony grup, pojedynczych wpisów, obu typów czy żadne. Dla Panelu podręcznego i karuzeli Essentials możesz niezależnie wybrać osobne wpisy, grupowanie według aplikacji lub same grupy z co najmniej dwoma widocznymi wpisami. Stuknij grupę w panelu, aby ją rozwinąć. Stuknij ikonę grupy na wyspie, aby zobaczyć jej powiadomienia i wybrać, które chcesz przeczytać.

[Przewodnik po wyspie (EN)](docs/ISLAND_FORK.md)

## Wyspa i Tasker

Chcesz pokazać na wyspie np. poziom baterii z Taskera? Zainstaluj osobno [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) i włącz dodatek w **Wyspa → Aplikacje na wyspie**. Jeśli kwadratowa karta zajmuje całą szerokość, sprawdź **Wyspa → Podsumowanie → Sekcje → Edytuj** i wypróbuj dwie kwadratowe karty z różnymi identyfikatorami. Zgodne dodatki mogą korzystać z koloru wyspy ustawionego w Essentials.

## Zrzuty ekranu

Zrzuty z oryginalnego Essentials:

<p align="center">
<img width="32%" alt="Upstream Essentials screenshot 1" src="https://github.com/user-attachments/assets/d57ae349-b2f1-45a6-bd37-df17c7fbcbeb" />
<img width="32%" alt="Upstream Essentials screenshot 2" src="https://github.com/user-attachments/assets/3352826c-6bac-4f7a-b521-8d93e7f69da3" />
<img width="32%" alt="Upstream Essentials screenshot 3" src="https://github.com/user-attachments/assets/34b9d52b-4c8-9a71-4f167fdf88d2" />
</p>

## O forku i tworzeniu z pomocą AI

Zacząłem rozwijać ten fork na własnym telefonie i uczyłem się z Codexem i GitHub Copilotem. Oryginał stworzyli [Sameera Sandakelum i współtwórcy](https://github.com/sameerasw/essentials/graphs/contributors).

[Zgłoś błąd](https://github.com/Nes0x/essentials/issues) · [Dokumentacja (EN)](docs/README.md) · [Kompilacja i rozwój (EN)](docs/DEVELOPMENT_GUIDE.md) · [Licencja MIT](LICENSE)
