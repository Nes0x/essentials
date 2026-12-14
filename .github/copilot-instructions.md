# Copilot cloud agent

Follow [AGENTS.md](../AGENTS.md) (Polish: [AGENTS.pl.md](../AGENTS.pl.md)) as the canonical project instructions. Read the referenced guides and tests before editing; do not duplicate or override their policy.

- Use the **Actions** execution environment so [Copilot setup steps](workflows/copilot-setup-steps.yml) are applied. The setup job uses Java 21, the existing Gradle wrapper, verified Android tools and the shared `scripts/setup.sh` to prepare dependencies. Do not run `scripts/codex-install.sh` on Actions.
- Keep SDK modules compatible with existing clients and TaskerIslandIntegration; do not combine upstream migration with unrelated changes.
- Follow the same verification policy as Codex: run the mandatory static checks; use focused local Gradle checks when needed. Do not repeat a full build merely to duplicate existing PR CI. Setup warms the fresh environment once per session, not after every edit.
- If setup failed or the network firewall blocks dependencies, report the exact failure. Do not bypass the firewall or silently accept new SDK licenses. Do not claim checks passed without results.
- Open a PR against this repository's main branch. Do not publish releases, access signing credentials, or change release gates without explicit owner approval.

## Polski

Stosuj [AGENTS.pl.md](../AGENTS.pl.md) oraz wspólne zasady projektu. Wybierz środowisko Actions, nie Cloud, aby uruchomić konfigurację instalacyjną. Nie uruchamiaj instalatora przeznaczonego dla Codexa. Wykonuj obowiązkowe kontrole statyczne, testy lokalne dobieraj do zmian, a końcową weryfikację pozostaw CI PR. Zgłaszaj błędy instalacji i rzeczywiste wyniki. Nie publikuj wydań bez zgody właściciela.
