# Island w forku Nes0x

[English](ISLAND_FORK.md) · [Polski](ISLAND_FORK.pl.md) · [Architektura (EN)](ISLAND.md) · [Utrzymanie](FORK.pl.md)

## Aktualizacja do 23.0-beta.2

W ustawieniach położenia nadal można osobno rozdzielić dymki na strony i włączyć rozszerzone dymki. Włączenie podziału zachowuje wybraną stronę. Szerokość dymka i okładkę ustawisz w sekcji multimediów. Dotychczasowe linki do tych opcji nadal działają. Podgląd w jednym wierszu i kapsułki wyspy zachowują zapisane wartości. Domyślnie obie opcje są wyłączone.

Po włączeniu podglądu w jednym wierszu użyj opcji **Zawsze rozwijaj dla**, aby wybrać aplikacje pomijające ten podgląd. Jawne reguły wyświetlania mają pierwszeństwo. Udostępniana konfiguracja wyspy nie zawiera listy aplikacji. Przed przesłaniem aktualizacji do galerii sprawdź, czy podgląd zawiera prywatne informacje.

Testowy APK debug z CI uruchom na osobnym urządzeniu lub emulatorze. Zachowaj zainstalowane wydanie i jego dane. Aktualizacja na miejscu wymaga APK podpisanego tym samym certyfikatem wydania.

## Reguły wyświetlania

W ustawieniach Island otwórz **Reguły wyświetlania**. Kreator prowadzi przez trzy kroki: Co (element i aplikacja, która go dostarcza), Kiedy (tryb ekranu i aktualnie używana aplikacja) oraz Jak (standard, rozwinięcie, jedna linia, same ikony lub ukrycie). W jednej regule możesz wybrać kilka elementów, aplikacji źródłowych, trybów ekranu i aplikacji na ekranie. Wybory w jednym polu są alternatywami (LUB), a warunki z różnych pól muszą pasować jednocześnie (I). Brak indywidualnych zaznaczeń oznacza brak ograniczenia w danym polu. Przełącznik pozwala wstrzymać regułę bez jej usuwania. Zapis tego samego zestawu warunków zastępuje regułę.

Kolejność dopasowania: konkretne źródło, aplikacja na ekranie, grupa, tryb (dokładne połączenie > stan pełnego ekranu > orientacja > dowolny). Pierwsza pasująca reguła wygrywa, także standardowa. Wielokrotny wybór ma taki sam priorytet jak równoważne pojedyncze wybory. Liczy się szczegółowość pasującego trybu ekranu; przy remisie zachowana jest kolejność zapisu. Wyjątki od ukrywania wybierasz niezależnie: orientacja pozioma, pełny ekran i używanie aplikacji źródłowej. Niezaznaczone ograniczenia nadal obowiązują. Jeżeli obowiązują dwa ograniczenia jednocześnie, oba muszą mieć zaznaczony wyjątek. Dotychczasowe reguły z włączonym wyjątkiem zachowują wszystkie trzy. Podgląd sprawdza regułę, nie dostępność usługi, blokadę, panel powiadomień, ograniczenia urządzenia składanego czy samego elementu.

W regule **Tylko ikony** dla powiadomień lub całej wyspy wybierz **Położenie ikon powiadomień**. Istniejące reguły korzystają z dodatkowego dymka, gdy jest włączony. Po jego wyłączeniu ikony wracają na wyspę. Wybierz **Zawsze na wyspie**, aby pozostawić ikony powiadomień na wyspie, gdy inne elementy korzystają z dymka. Reguła wybranego powiadomienia określa położenie całego stosu.

Reguły dotyczą żądań automatycznych. Widoczne ikony można nadal otwierać ręcznie. Brakujący widok nie jest generowany sztucznie. Ukrywanie dotyczy poszczególnych elementów, także mieszanego stosu powiadomień.

Przykłady:
- Pełny ekran + Powiadomienia + wybrany komunikator + Jedna linia + wyjątek dla pełnego ekranu pozwala na komunikator mimo domyślnego ukrycia.
- Aplikacja wideo na ekranie + Cała wyspa + Same ikony ogranicza automatyczne rozwijanie.
- Aplikacja źródłowa + Ukryj pomija ją w wyspie, bez usuwania powiadomienia Androida.

## Powiadomienia

W sekcji **Konwersacje i powtórzenia** włącz **Łącz wiadomości w rozmowy**. Rozpoznana edycja zastępuje poprzednią treść w tym samym miejscu. Gdy komunikator zmienia czas wiadomości, wyspa sprawdza nadawcę i sąsiednie wiadomości. Pojedyncza wiadomość z nowym czasem bez pasującej historii może nadal pojawić się jako nowa. Sekcja **Kolejka i czas wyświetlania** zawiera pauzę przy dotyku, czas dla aplikacji i ustawienia zaległych powiadomień. Filtr dymków Androida znajdziesz w sekcji **Źródła powiadomień**.

Przy włączonym grupowaniu wyspa rozpoznaje korektę po zmianie klucza powiadomienia, jeśli aplikacja podaje ten sam skrót rozmowy. Edycja zachowuje pozycję w centrum i kolejce oczekujących powiadomień. Jeśli razem z edycją przyjdzie nowa odpowiedź, tylko ona zostanie dopisana. Starsze powiadomienie Androida nie nadpisze nowszej korekty.

W opcjach centrum powiadomień włącz **Panel powiadomień** (domyślnie wyłączony). Przytrzymaj ikonę powiadomienia na wyspie. Przewijaj listę, dotknij tytułu, by zobaczyć szczegóły, lub strzałki, by zwinąć panel. Krzyżyk usuwa powiadomienie także z Androida. „Wyczyść wszystko” obejmuje tylko usuwalne wpisy z listy, również poza ekranem. Panel jest niedostępny przy ukrytej treści na blokadzie.

W ustawieniach powiadomień wyspy można zmienić poniższe opcje. Fork rozdziela czas życia kolejki od widoczności. Ukryte wpisy mogą wrócić po zmianie warunków. Kolejność ikon pozostaje stabilna przy otwartej karcie; kolejka preferuje usuwanie zarchiwizowanych wpisów zamiast oczekujących wiadomości lub otwartej karty.

- Grupowanie rozmów (domyślnie wyłączone): dopisuje wiadomości do tej samej karty i wznawia pełny czas. Rozpoznanie zależy od metadanych powiadomienia.
- Nie powtarzaj pokazanych powiadomień (domyślnie włączone): nie odtwarza ponownie aktywnych powiadomień, które już się pojawiły.
- Pauza przy dotyku (włączona): przytrzymanie wstrzymuje monotoniczne odliczanie, zwolnienie wznawia pozostały czas. Nowa wiadomość podczas przytrzymania otrzymuje pełny czas po zwolnieniu.
- Podczas pisania szybkiej odpowiedzi wyspa nie zwija się automatycznie, nawet przy wyłączonej pauzie przy dotyku. Po wysłaniu lub anulowaniu odpowiedzi odliczanie zaczyna się od nowa. Karta może zniknąć, jeśli aplikacja usunie powiadomienie.
- Czas dla aplikacji: 2–60 sekund. Usunięcie wyjątku przywraca czas globalny. Osobny czas OTP ma pierwszeństwo, jeśli występuje.
- Dymki: show (domyślnie, pokazuj), open (ukryj otwarte/ukryte przez system dymki), all (dodatkowo pozostaw pozostałe powiadomienia dymkowe jedynie w centrum wyspy po odblokowaniu). W trybach open i all ukrywane są powiadomienia oznaczone jako suppressed. Pozostałe filtry i stan blokady nadal obowiązują.

Opcje te nie zastępują uprawnień systemowych, trybu Nie przeszkadzać ani ustawień aplikacji.

## Wbudowane źródła

Rozpoznawanie minutników i stoperów obejmuje obsługiwane formaty powiadomień zegara i widoki niestandardowe. Opcje minutników uwzględniają nagrywanie ekranu. Kalendarz raportuje brak uprawnień lub wydarzeń, latarka brak obsługi/dostępności/odczytu, a nawigacja rozróżnia oczekiwanie i ukrywanie w Android Auto. Dostępność zależy od urządzenia i implementacji powiadomień. Wymuszenie sterowania latarką może kolidować z aparatem.

## Dostawcy i automatyzacja

Zainstaluj osobno [Tasker Island Integration](https://github.com/Nes0x/TaskerIslandIntegration) i zatwierdź dostawcę w Island. SDK forka dodaje opcjonalne expandedTimeoutMs i onExpandedTimeout w IslandItemPayload oraz onDismiss w IslandInteractionsPayload. [Kontrakt dostawcy (EN)](ISLAND_PROVIDERS.md#fork-provider-extensions). Ogólne sterowanie Essentials to odrębny interfejs ([opis](EXTERNAL_CONTROL.md)).

Elementy wysłane przez Tasker Island Integration pozostają widoczne po otwarciu tej aplikacji, nawet gdy wyspa ukrywa treści z aktywnej aplikacji. Nadal obowiązują ustawienia ekranu i własne reguły wyświetlania.

## Rozwiązywanie problemów

Gdy nie ma wyspy, sprawdź usługę dostępności, uprawnienie źródła, jego włączenie, stan ekranu oraz podgląd reguł. Przy powiadomieniach sprawdź dostęp do powiadomień, filtry aplikacji, dymki i grupowanie. Przy Taskerze sprawdź zatwierdzenie dostawcy, publikację elementu i reguły integracji zewnętrznych. Zgłaszając błąd, podaj wersję Androida, urządzenie, kompilację i kroki; usuń prywatną treść powiadomień.

Kod: IslandDisplayPolicy.kt, IslandController.kt, NotificationQueue.kt, PopupCountdown.kt, ForkNotificationSettings.kt, BubblePolicy.kt, ChronometerRepository.kt, IslandPayload.kt. Testy: [przewodnik forka](FORK.pl.md).

### Gdzie znaleźć ustawienia wyspy

Na głównym ekranie wyspy źródła są pogrupowane według zastosowania. Powiadomienia można otworzyć bezpośrednio z kategorii konfiguracji lub z ustawień źródła. Grupowanie nie zmienia priorytetu wyświetlania. W edycji priorytetów można zmienić kolejność źródeł lub przywrócić ukryte elementy; zapis zatwierdza kolejność i ukrycie. Anulowanie zmian kolejności zachowuje zapisany układ, a zmiany przełączników nadal działają natychmiast.

### Spójna kolejność powiadomień i czasy wyświetlania

Zwinięte ikony, rozwinięty pasek i panel powiadomień korzystają ze wspólnej kolejności wizualnej; grupy pozostają razem po rozwinięciu. Automatyczne prezentowanie nowych powiadomień nadal korzysta z osobnej kolejki. Dotknięcie grupy ikon otwiera pierwszą ikonę. Czas wyświetlania obejmuje krótki podgląd, rozwiniętą kartę, pozostawianie ikon oraz czasy dla aplikacji. Przy włączonym centrum aktywne ikony pozostają do usunięcia powiadomień, a w sortowaniu dynamicznym zapisany czas określa pierwszeństwo ostatnio pokazanego powiadomienia. Na urządzeniach nieskładanych widoczność w poziomie ustawia się w Zachowaniu; Położenie prowadzi do tego ustawienia i zachowuje regulację geometrii. Profile orientacji urządzeń składanych zachowują własne opcje. Zapisane preferencje pozostają bez zmian.

Włącz **Nie zwijaj podczas czytania** w Czas wyświetlania → Rozwinięta karta, aby zatrzymać odliczanie dla ręcznie rozwiniętych zwykłych powiadomień. Nowe powiadomienia czekają podczas czytania; po zwinięciu wraca normalna obsługa. Usuwanie przez system, prywatność i kody jednorazowe zachowują dotychczasowe zasady. Domyślnie opcja jest wyłączona dla zgodności z poprzednimi wersjami.

Ręczne przeglądanie zachowuje kolejność widocznych ikon, także powiadomień z centrum. Długi tekst można przewijać; wyspa pokazuje jedynie treść przekazaną przez Androida i aplikację źródłową. Rozpoznane edycje i zmiany w historii z niezmienionym punktem odniesienia aktualizują rozmowę bez ponownego podglądu; nie każda zmiana bez metadanych jest jednoznaczna.

Rozwinięty pasek zachowuje fizyczną kolejność ikon od lewej do prawej ze zwiniętej wyspy, także przy kamerze na środku i obu stronach dymka. Kolejność jest blokowana już w momencie żądania rozwinięcia, przed asynchronicznym przejściem. Wybranie ikony nie przewija paska, jeśli wszystkie ikony się mieszczą. Całą treść powiadomienia (tekst i obraz) można przewijać ze wskaźnikiem przewijania i podtrzymaniem czasu wyświetlania; gesty karty działają poza treścią. Obsługa dymków rozmów Androida ma osobną sekcję, z zachowaniem zapisanych trybów. Wyspa ma dostęp wyłącznie do tekstu przekazanego przez Androida.

Gdy powiadomienia z aplikacji na ekranie są ukrywane, nowe powiadomienia czekają na opuszczenie tej aplikacji. Jeśli nadal są aktywne, wyspa stosuje aktualne reguły i czas wyświetlania. Usunięcie powiadomienia w Androidzie anuluje oczekiwanie. Reguła Ukryj oraz ograniczenia ekranu i prywatności nie odkładają powiadomień. Przy wyłączonej kolejce wyświetlane jest najnowsze pasujące powiadomienie.

Usuwane kółka powiadomień zmniejszają się i płynnie zanikają, a pozostałe zachowują kolejność i przesuwają się na wolne miejsce. Animacja korzysta z ustawionej prędkości animacji wyspy.
