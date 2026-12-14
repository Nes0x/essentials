# Przewodnik techniczny (PL)

[English — pełne referencje](README.md#technical-reference) · [Polski](README.pl.md)

## Architektura i moduły

Aplikacja używa MVVM, Kotlin, Jetpack Compose i Material 3. UI komunikuje się z ViewModelami, repozytoriami i kontrolerami. SettingsRepository zapisuje preferencje w essentials_prefs; bardziej złożone struktury mogą być serializowane w JSON. Usługi Androida dostarczają dane i uruchamiają działania.

Główne pakiety: data (repozytoria), domain (modele, rejestry, kontrolery), services, ui, utils, viewmodels, external i island. Moduły Gradle: app, island-sdk, island-sdk-compose, stub. Zobacz [architekturę](ARCHITECTURE.md), [strukturę](STRUCTURE.md) i [moduły funkcjonalne](FEATURES_MODULES.md).

Island: plugin publikuje IslandItem → IslandController wybiera stan i element → IslandRoot renderuje → IslandWindowHost obsługuje okna. IslandCoordinator łączy usługę dostępności, konfigurację, pluginy oraz filtrowanie. Fork dodaje IslandDisplayPolicy i rozdzielenie widoczności od życia powiadomień. Pluginy nie powinny samodzielnie sterować oknem. [Pełny opis](ISLAND.md), [zmiany forka](ISLAND_FORK.pl.md).

## Dostawcy Island

Aplikacja dostawcy deklaruje IslandProviderService lub ComposeIslandProviderService; Essentials wykrywa ją i wiąże za zgodą użytkownika. Dane są przesyłane przez kontrakt SDK/AIDL; host kontroluje animacje, priorytet, okno i uprawnienia. Widoki Compose dostawcy wymagają obsługi powierzchni (Android 11+). Klucze elementów powinny być unikatowe. Pusta lista items usuwa elementy dostawcy. Nie traktuj API jako dowolnego dostępu do danych telefonu.

Rozszerzenia forka: expandedTimeoutMs (opcjonalne, 0–86 400 000 ms po sanitizacji; 0 wyłącza automatyczny timeout), onExpandedTimeout (akcja po czasie zamiast zwykłego zwinięcia), interactions.onDismiss (akcja odrzucenia). Brak nowych pól zachowuje domyślne zachowanie hosta. Podczas przytrzymania i innych blokad kontroler nie uruchamia zwykłego odliczania. [Przykłady i bezpieczeństwo](ISLAND_PROVIDERS.md).

Host odrzuca spóźnione odpowiedzi dotyczące zastąpionych lub zwolnionych powierzchni oraz ogranicza ponowienia przy braku gotowości lub odpowiedzi dostawcy. Nowe żądanie lub ponowna gotowość dostawcy rozpoczyna nową generację. Dostawca nadal powinien zwalniać własne zasoby. Zmiana nie dodaje pól do payloadu; test regresji: `RemoteSurfaceLifetimeTest`.

## Ogólne sterowanie zewnętrzne

Nie należy mylić z SDK dostawców. ExternalActionReceiver i ExternalControlProvider wymagają uprawnienia com.sameerasw.essentials.permission.EXTERNAL_CONTROL; ExternalTokenActionReceiver wymaga tokenu użytkownika i jawnego komponentu. Token ustawiany jest w ustawieniach uprawnień, nie jest eksportowany do kopii. Pięć błędnych prób powoduje blokadę na 60 sekund. Ścieżki obejmują settings, caffeinate, location_alarm, tile i modes. Handler settings ogranicza dostępne typy i nie udostępnia tokenu. [Kontrakt, parametry i przykłady](EXTERNAL_CONTROL.md).

## Usługi i uprawnienia

Island korzysta z usługi dostępności; dane powiadomień wymagają dostępu do powiadomień, wydarzenia — kalendarza. Funkcje modyfikujące system mogą potrzebować WRITE_SECURE_SETTINGS, Shizuku lub roota, zależnie od operacji i urządzenia. Kafelki dotyczą m.in. latarki, DNS, odświeżania, baterii, trybów dźwięku i zamrażania aplikacji. [Macierz uprawnień](SERVICES_AND_PERMISSIONS.md).

Dodając kafelek, utwórz TileService według BaseTileService, zarejestruj w manifeście, dodaj zasoby językowe, QsTileRegistry, QsTileActionRouter i ustawienia kafelków; uwzględnij widgety. [Instrukcja z kodem](ADD_QS_TILE.md).

## Urządzenia składane i pasek stanu

Profile pozycji aparatu dla Duo, Island i Status Glance korzystają z rozdzielczości aktywnego wyświetlacza; można rozdzielić orientacje. Brak ustawienia dziedziczy profil ekranu, następnie ustawienie globalne. Ekrany o tej samej rozdzielczości mogą współdzielić klucz. [Szczegóły](foldable-camera-profiles.md). [Eksperyment detekcji panelu](statusbar-detection-test.md) nie jest gwarancją kompatybilności. [Katalog ustawień Androida](android_settings_reference.md) to referencja systemowa, nie lista funkcji forka.

## Praca nad kodem

JDK 21, Android SDK 37 z minor 1, wrapper Gradle. Korzystaj z komponentów UI i rejestrów zamiast tworzenia równoległych mechanizmów; polskie tłumaczenia zapisuj w values-pl. Rozdziel zmiany forka od upstreamu, uruchom kontrole statyczne, a testy Gradle lokalnie tylko w razie potrzeby. Końcową weryfikację PR zapewnia CI; funkcje usług sprawdzaj również na urządzeniu. [Utrzymanie i polecenia](FORK.pl.md), [pełne konwencje](DEVELOPMENT_GUIDE.md).
