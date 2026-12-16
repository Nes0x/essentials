# essentials

Check `git status -sb`, remotes and recent history against current `origin/main`. Preserve local edits. Target `main` on a focused branch. Use English for technical docs, Conventional Commits and release notes.

Read the relevant [fork regression checks](docs/FORK.md#fork-regression-map) and tests before editing. See the [development guide](docs/DEVELOPMENT_GUIDE.md) for architecture. Keep upstream contributions, published release migrations (including betas) and fork changes separate. Preserve merge ancestry.

- Preserve app identity, preferences, upstream behavior and older Island clients. For SDK changes follow the [compatibility checks](docs/FORK.md#sdk-compatibility).
- Update the affected regression row and both root READMEs (EN/PL). Keep other documentation in English. Put Polish strings in `values-pl` and keep `values-pl-rPL` empty.

## Release notes

- Before a release run, use `python3 scripts/release_notes.py --review` and inspect the complete source diff from the previous first-parent fork release tag. Fetch release tags if needed; the release workflow refuses to proceed without a previous tag. The previous tag may be a beta; do not repeat changes already documented in that release.
- Write concise, professional English notes describing verified user-visible behavior. Review code changes, not commit titles. Consolidate related changes, remove duplicates and omit routine maintenance and internal implementation details.
- Use only non-empty `## New Features`, `## Improvements`, `## Bug Fixes`, `## Performance` and `## Breaking Changes` sections, in that order; omit sections with no changes. Clearly state compatibility effects and required migration steps.
- Never present existing behavior as new or include unverified claims. Keep the notes exclusively in English regardless of the source commit language.
- Supply the curated notes in the release workflow dispatch. It validates the section format before building/signing; the resulting draft is verified before publication. Review the authored notes against the diff before dispatching; choose draft mode when the release should remain unpublished.
- The validator enforces structure and duplicate-free bullets, not factual accuracy or language. The release owner must verify the English wording against the source diff.

## Verification

- Run `bash scripts/verify.sh static` (includes staged and unstaged diff checks). Review new files and links. Documentation alone needs no Gradle.
- In Codex, source `scripts/codex-env.sh` before direct wrapper calls. Reuse caches and [provision only when needed](docs/CODEX_ENVIRONMENT.md). Use focused tests or module compilation for risky changes and diagnostics.
- Check existing PR runs for the exact head SHA. Require relevant CI before merging. Fix failures and cover missing checks locally or in build-only CI without duplicating builds. Report local, CI and device results separately.
- Follow the [release gates](docs/RELEASING.md). Preserve keys, tags and history. Never publish without explicit owner approval.
