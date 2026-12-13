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
- Source pushes to main may publish signed APKs. Check existing runs for the commit before manual Actions; avoid duplicate builds.
- Keep both language versions of fork docs in sync when changing behavior. Determine current SHA, issues and history from Git, Issues and Actions.
