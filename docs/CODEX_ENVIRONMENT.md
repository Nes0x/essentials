# Codex Cloud / Środowisko Codex

## English

Select the PR branch until merged. Use a private Linux x86_64 environment with Bash, Python 3, Git, curl, unzip, tar and sha256sum. Review the [Android SDK terms](https://developer.android.com/studio/terms) before installation. Keep the standard package domains enabled, including Google Maven, Gradle and Maven Central. Allow HTTPS to `corretto.aws`, `api.foojay.io` and `jitpack.io`. Paste this install script into Codex settings.

```bash
#!/usr/bin/env bash
set -euo pipefail
cd /workspace/essentials
bash scripts/codex-install.sh
```

The installer checks archive digests, installs Amazon Corretto 21 (required by the Gradle daemon) and Android command-line tools under `/workspace`, runs `bash scripts/setup.sh` and repeats full verification offline. The installer limits Gradle to two workers and runs Kotlin in the Gradle process to avoid a second JVM heap. For manual builds on these machines append `--max-workers=2 -Pkotlin.compiler.execution.strategy=in-process` to the verification command. Preserve `/workspace/.gradle` between runs. For direct Gradle commands first run `source scripts/codex-env.sh`. With tools already installed, run `bash scripts/setup.sh` to refresh dependencies.

This installs missing Android SDK packages (compile platform is read from the build file; Build Tools default to 36.0.0), runs the documented checks and warms Gradle caches using real unit tests and a debug APK. Use the Gradle wrapper; do not clean caches or install a separate Gradle version unnecessarily.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline
```

Follow AGENTS.md: static checks are the local baseline, focused local Gradle tests or compilation are optional when useful, and GitHub Actions performs final verification of the PR. The tests/full modes are available for deliberate local diagnostics, not mandatory on every change. Offline verification is only for cache/environment diagnostics. Existing Gradle caching settings remain unchanged. Report real results separately from device and CI checks. No signing secrets or releases are needed. Publish the tested environment in Codex Cloud and republish after changes to required tools or dependencies. The repository alone cannot publish the environment.

### GitHub Copilot cloud agent

The default branch includes [Copilot Setup Steps](../.github/workflows/copilot-setup-steps.yml). It prepares Temurin JDK 21, validates the Gradle wrapper, verifies the Android command-line tools archive and runs the shared `scripts/setup.sh` with two Gradle workers, in-process Kotlin and build caching. This is separate from the Codex installer. Use the existing setup workflow to diagnose provisioning; do not expose signing credentials to the agent.

## Polski

Do czasu scalenia wybierz gałąź PR. Użyj prywatnego środowiska Linux x86_64 z Bash, Pythonem 3, Git, curl, unzip, tar i sha256sum. Przed instalacją przeczytaj [warunki Android SDK](https://developer.android.com/studio/terms). Zachowaj standardowe domeny pakietów, w tym Google Maven, Gradle i Maven Central. Zezwól na HTTPS do `corretto.aws`, `api.foojay.io` i `jitpack.io`. W ustawieniach Codex wklej poniższy skrypt instalacyjny.

```bash
#!/usr/bin/env bash
set -euo pipefail
cd /workspace/essentials
bash scripts/codex-install.sh
```

Instalator sprawdza sumy kontrolne, instaluje Amazon Corretto 21 (wymagany przez proces Gradle) i narzędzia Android w `/workspace`, uruchamia `bash scripts/setup.sh` i powtarza pełną weryfikację offline. Instalator ogranicza Gradle do dwóch wątków roboczych i uruchamia Kotlin w procesie Gradle, aby uniknąć drugiej sterty JVM. Na maszynach z 8 GiB RAM przy ręcznej kompilacji dodaj `--max-workers=2 -Pkotlin.compiler.execution.strategy=in-process` do polecenia weryfikacji. Zachowaj `/workspace/.gradle` między uruchomieniami. Przed bezpośrednim użyciem Gradle wykonaj `source scripts/codex-env.sh`. Po instalacji narzędzi odświeżaj zależności poleceniem `bash scripts/setup.sh`.

Skrypt instaluje brakujące pakiety SDK (platforma z konfiguracji kompilacji, domyślne Build Tools 36.0.0), uruchamia kontrole, testy i buduje APK debug, przygotowując cache Gradle. Używaj Gradle Wrapper, nie czyść cache bez potrzeby.

```bash
bash scripts/verify.sh static
bash scripts/verify.sh tests
bash scripts/verify.sh full
bash scripts/verify.sh full --offline
```

Stosuj AGENTS.md: lekkie kontrole są lokalną podstawą, ukierunkowane testy Gradle lub kompilacja lokalna są opcjonalne, gdy pomagają, a GitHub Actions wykonuje końcową weryfikację PR. Tryby tests/full służą świadomej diagnostyce lokalnej, nie są obowiązkowe przy każdej zmianie. Offline służy tylko diagnostyce cache/środowiska. Istniejąca konfiguracja cache Gradle pozostaje bez zmian. Raportuj rzeczywiste wyniki oddzielnie od CI i testów urządzenia. Nie dodawaj kluczy podpisujących ani nie publikuj aplikacji. Opublikuj przetestowane środowisko w Codex Cloud i aktualizuj je po zmianach narzędzi lub zależności. Repozytorium nie może samodzielnie opublikować środowiska.

### Agent GitHub Copilot w chmurze

Główna gałąź zawiera [Copilot Setup Steps](../.github/workflows/copilot-setup-steps.yml). Workflow przygotowuje Temurin JDK 21, sprawdza Gradle Wrapper i sumę kontrolną archiwum narzędzi Android, a następnie uruchamia wspólny `scripts/setup.sh` z dwoma workerami Gradle, Kotlinem w procesie Gradle i cache kompilacji. Jest niezależny od instalatora Codex. Problemy z przygotowaniem środowiska diagnozuj w istniejącym workflow; nie udostępniaj agentowi danych podpisujących.
