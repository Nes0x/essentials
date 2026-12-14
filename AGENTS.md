# Nes0x/essentials

[English](AGENTS.md) · [Polski](AGENTS.pl.md)

Read [Fork guide](docs/FORK.md) before changes; use [Development guide](docs/DEVELOPMENT_GUIDE.md) for architecture and upstream conventions.

## Session start

1. Check git status -sb, git remote -v and git log -3 --oneline. Local working branch may be work; preserve user's existing changes.
2. Decide whether work targets fork main or upstream. Migrate from published releases, including beta.
3. Find the regression-map row and read the indicated tests. SDK changes must consider older clients and Tasker Island Integration.

## Work and verification

- Separate upstream migration, feature changes and cleanup; limit formatting to edited areas and preserve merge ancestry.
- Store Polish translations in values-pl; values-pl-rPL inherits them.
- Always run `python3 scripts/check_fork.py` and `git diff --check` (including staged changes); review new files. Run `python3 scripts/validate_strings.py --strict` when resources/translations change. Documentation-only changes do not require Gradle.
- For code changes, use focused tests or compile the affected module locally when useful for debugging, especially for risky logic, SDK/ABI changes or regressions. Use the existing environment and cache; do not routinely run the complete test suite or assemble APKs locally just to repeat CI.
- GitHub Actions is the default final verification: submit changes to a PR and check the existing workflows for the exact head SHA. Require successful relevant CI checks before merging; fix failures, and use build-only CI or equivalent local checks when a required check is not covered. Do not start duplicate runs. Do not claim unrun checks passed.
- Full local builds/tests, offline benchmarks, provisioning and device/emulator tests are on demand (e.g. diagnosing failures, environment changes or explicit requests). Never skip compatibility or release gates; report local, CI and device results separately.
- Use English Conventional Commits and release notes. Android CI & Release APK runs on code PRs to main, not main pushes. Verify direct main changes using manual build-only Android CI & Release APK if not publishing; do not dispatch a second build for an already verified release. Main pushes never publish. Use manual Android CI & Release APK in build mode by default; never publish without explicit owner approval. Preserve signing keys, published tags and commit history. See docs/RELEASING.md.
- Keep both language versions of fork docs in sync when changing behavior. Determine current SHA, issues and history from Git, Issues and Actions.

- For a new or outdated Codex environment, follow [environment setup](docs/CODEX_ENVIRONMENT.md). Use the verification policy above for fork work; upstream contribution instructions still apply to upstream submissions. Use `bash scripts/verify.sh` only in the appropriate mode. Reuse prepared dependencies; do not clean Gradle caches without a reason.

- Follow [ecosystem standards](docs/ECOSYSTEM_STANDARDS.md). Keep project-specific behavior and upstream compatibility intact.
