# Ecosystem standards

Essentials owns the Island SDK; TaskerIslandIntegration consumes an explicitly pinned revision. Keep both projects independent, preserve package IDs, certificates, release history and upstream compatibility.

## Engineering

- Use JDK 21, Gradle wrapper with SHA-256, aligned AGP, Kotlin, compile SDK and shared dependency aliases. Keep min/target SDK and shrinking settings application-specific until tested.
- Use short-lived `feat/`, `fix/`, `refactor/`, `docs/`, `ci/`, `chore/` branches and English Conventional Commits; PRs target main. Do not force-push main.
- Run static checks first; focused local tests when needed. GitHub Actions verifies the exact PR head; never duplicate a run or claim unrun tests passed.
- Android CI & Release APK runs on code PRs, never publishes on push. Manual modes: build, draft, prerelease, stable. Signing and publishing are separate, restricted to manual main runs. Keep existing workflow paths if run numbers affect version codes.
- Validate SDK compatibility with pinned releases and current main. Test coordinated changes in a separate workspace; never reset another checkout. Release only against clean, pinned dependencies.
- Use Material 3, dynamic color where supported, accessible labels, scalable text, consistent errors, dark mode and matching Polish/English terminology. Share UI only when behavior is genuinely shared.
- Use least privilege, immutable Action SHAs, verified downloads, independent signing keys and release SHA256SUMS. Review dependency updates and licenses; no automatic release or dependency merge.
- Keep user documentation simple, bilingual and separate from engineering details. Preserve existing links and upstream attribution.

## Verification

Run `bash scripts/verify.sh static`, `tests`, or `full` as appropriate. For cross-project work check out both repos side by side, use explicit SDK paths and report both SHAs. Record local, CI, emulator and physical-device results separately.
