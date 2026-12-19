# essentials

Check `git status -sb`, remotes and recent history against current `origin/main`. Preserve local edits. Target `main` on a focused branch. Use English for technical docs, Conventional Commits and release notes.

Read the relevant [fork regression checks](docs/FORK.md#fork-regression-map) and tests before editing. See the [development guide](docs/DEVELOPMENT_GUIDE.md) for architecture. Keep upstream contributions, published release migrations (including betas) and fork changes separate. Preserve merge ancestry.

- Preserve app identity, preferences, upstream behavior and older Island clients. For SDK changes follow the [compatibility checks](docs/FORK.md#sdk-compatibility).
- For UI work, follow [UI defaults](docs/DEVELOPMENT_GUIDE.md#ui-defaults): reuse the existing theme and components, group related settings, and use one meaningful Material-style icon where it helps navigation or explains a state. Avoid decorative duplicates and keep actions and required information readable without icons.
- Keep descriptions of what features do visible beneath their titles. Use the shared `MessageIcon` only for technical states such as waiting, missing access, limitations and errors. Do not repeat icon text below the title. Keep short required actions, recovery instructions, and consequential confirmations visible. See the [settings message standard](docs/DEVELOPMENT_GUIDE.md#settings-messages).
- Update the affected regression row and both root READMEs (EN/PL). Keep other documentation in English. Put Polish strings in `values-pl` and keep `values-pl-rPL` empty.

## Release notes

- Include `## Release notes` in the PR body. Use the [shared format](docs/RELEASING.md#release-notes) with `###` categories and concise English bullets, or `None` for internal changes. Verify each claim against the diff. Explain migrations, consolidate related changes and exclude implementation details, titles and test logs.
- The generator reads merged PR descriptions. Keep the historical backfill closed to new entries. Correct the PR body for lasting changes. Use `release_notes` only for an optional full replacement for one run.
- Review both ranges in the read-only preview before requesting a release. Betas cover changes since the last publication. Stable includes every change since the last stable release, even on the same commit as a beta. Never dispatch a publishing mode without explicit owner approval.

## Pull request handoff

- Leave work as draft while it is incomplete. If work is finished and the request allows automatic merge, create a ready PR or use authenticated `gh pr ready` (or GitHub's Ready for review action) as the final handoff. Never assume a green draft is finished. If explicitly asked not to merge, leave the PR in draft or use `no-auto-merge`; do not promote it just to start CI.
- GitHub Copilot cloud-agent approval is separate. Do not waive GitHub's approval requirement for Copilot workflow runs to make a PR move automatically.

## Verification

- Run `bash scripts/verify.sh static` (includes staged and unstaged diff checks). Review new files and links. Documentation alone needs no Gradle.
- In Codex, source `scripts/codex-env.sh` before direct wrapper calls. Reuse caches and [provision only when needed](docs/CODEX_ENVIRONMENT.md). Use focused tests or module compilation for risky changes and diagnostics.
- Check existing PR runs for the exact head SHA. Require relevant CI before merging. Fix failures and cover missing checks locally or in build-only CI without duplicating builds. Report local, CI and device results separately.
- Follow the [release gates](docs/RELEASING.md). Preserve keys, tags and history. Never publish without explicit owner approval.
