# Codex Cloud / Środowisko Codex

## English

Create a private reusable Codex Cloud environment for this repository. Provide JDK 21, Python 3, Git and Android command-line tools; set JAVA_HOME, PATH and ANDROID_HOME consistently. Review required Android SDK licenses before accepting them. Run the install script from the repository root:

```bash
bash scripts/setup.sh
```

This installs missing Android SDK packages (compile platform is read from the build file; Build Tools default to 36.0.0), runs the documented checks and warms Gradle caches using real unit tests and a debug APK. Use the Gradle wrapper; do not clean caches or install a separate Gradle version unnecessarily.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline
```

Use the static mode for documentation-only work only when allowed by AGENTS.md; retain all mandatory checks. Use tests for code changes and full for build verification; offline is a cache diagnostic, not a guarantee of build success. Existing Gradle caching settings remain unchanged. Report real results separately from device and CI checks. No signing secrets or releases are needed. Publish the tested environment in Codex Cloud and republish after changes to required tools or dependencies. The repository alone cannot publish the environment.

## Polski

Utwórz prywatne środowisko Codex Cloud dla tego repozytorium. Zapewnij JDK 21, Python 3, Git i narzędzia wiersza poleceń Android SDK; ustaw JAVA_HOME, PATH oraz ANDROID_HOME. Przejrzyj wymagane licencje SDK przed ich akceptacją. W katalogu głównym uruchom:

```bash
bash scripts/setup.sh
```

Skrypt instaluje brakujące pakiety SDK (platforma z konfiguracji kompilacji, domyślne Build Tools 36.0.0), uruchamia kontrole, testy i buduje APK debug, przygotowując cache Gradle. Używaj Gradle Wrapper, nie czyść cache bez potrzeby.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline
```

Tryb static stosuj do dokumentacji tylko, gdy pozwala na to AGENTS.md; zachowaj obowiązkowe kontrole. Tryb tests uruchamia testy, full także buduje APK debug. Offline służy do sprawdzania cache i nie gwarantuje sukcesu. Istniejąca konfiguracja cache Gradle pozostaje bez zmian. Raportuj rzeczywiste wyniki oddzielnie od CI i testów urządzenia. Nie dodawaj kluczy podpisujących ani nie publikuj aplikacji. Opublikuj przetestowane środowisko w Codex Cloud i aktualizuj je po zmianach narzędzi lub zależności. Repozytorium nie może samodzielnie opublikować środowiska.
