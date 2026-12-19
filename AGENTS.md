# Essentials fork

## Before editing

- Check `git status -sb`, remotes and recent history against `origin/main`. Use a focused branch targeting `main` and preserve local edits.
- Read the relevant [fork regression checks](docs/FORK.md#fork-regression-map) and [development guide](docs/DEVELOPMENT_GUIDE.md).
- Preserve app identity, preferences and older Island clients. Keep upstream and fork changes separate, and preserve merge ancestry. Follow the [SDK checks](docs/FORK.md#sdk-compatibility) when changing the SDK.

## UI and documentation

- Follow [UI defaults](docs/DEVELOPMENT_GUIDE.md#ui-defaults). Reuse the theme and components, group related settings, and use one meaningful Material-style icon without repeating it nearby.
- Keep useful descriptions visible. Use `MessageIcon` for technical status, without repeating its text. Follow the [settings message rules](docs/DEVELOPMENT_GUIDE.md#settings-messages).
- Put Polish strings in `values-pl`, not `values-pl-rPL`. Update both READMEs and the relevant regression row when behavior changes. Write technical docs and commit messages in English; use Conventional Commits.

## Verification

- Run `bash scripts/verify.sh static` and check new links. Docs-only work needs no Gradle. For code, run the relevant tests; see [Codex setup](docs/CODEX_ENVIRONMENT.md) before invoking Gradle in Codex.
- Check CI for the exact PR head before merging. Distinguish local checks, CI, and device results.

## Pull request handoff

- Leave unfinished work in draft. Mark it ready only when finished and permitted. If asked not to merge, leave the PR in draft or use `no-auto-merge`. Follow [manual review rules](docs/RELEASING.md#pr-readiness-and-build). Do not bypass Copilot workflow approvals.

## Release notes

- Add `## Release notes` to the PR using the [English format](docs/RELEASING.md#release-notes). Describe verified user-visible changes, or use `None` for internal work.
- Follow the [release checklist](docs/RELEASING.md#release-checklist) for preview and publication. Check both the beta and stable ranges in the read-only preview. Preserve signing keys, tags and history. Never publish without explicit owner approval.
