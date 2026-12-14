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
- Run python3 scripts/check_fork.py, applicable checks in the guide and git diff --check. Review new and staged files; report actual tests separately from device/runner checks.
- Use English Conventional Commits and release notes. Main pushes never publish under the new workflow. Use manual Release APK in build mode by default; never publish without explicit owner approval. Preserve signing keys, published tags and commit history. See docs/RELEASING.md.
- Keep both language versions of fork docs in sync when changing behavior. Determine current SHA, issues and history from Git, Issues and Actions.

- For a new or outdated Codex environment, follow [environment setup](docs/CODEX_ENVIRONMENT.md). Use `bash scripts/verify.sh` with the appropriate mode, keeping all mandatory checks. Reuse prepared dependencies; do not clean Gradle caches without a reason.
