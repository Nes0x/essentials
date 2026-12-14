# Build and release policy

Use the Actions tab. Android CI & Release APK validates code on code pull requests to main without signing or publishing. A direct main push does not start Android CI; run manual Release APK in build mode if the commit will not be published. Debug APK artifacts are temporary for emulator smoke tests. Documentation & Validation checks translations and fork settings. Upstream Sync prepares review branches; never merge an upstream release without review.

Run Android CI & Release APK on main with release_mode = build (default, signed artifact only), draft (verified draft), prerelease or stable. Stable requires a non-beta version. Inspect the signed APK, source archive, SHA256SUMS.txt and commit before publishing. Retain the existing signing key and package ID. Do not overwrite or delete published releases. Preserve upstream versionName and tag ancestry; check versionCode against previously distributed APKs before release. Never publish without explicit owner approval.

Use English Conventional Commits and release notes; keep historical SHAs intact. Update English and Polish documentation together. Test SDK compatibility with TaskerIslandIntegration before SDK changes are released.

## Historical descriptions

Run `python3 scripts/translate_release_notes.py` with authenticated GitHub CLI to preview the exact English-only changes to existing releases. After reviewing the diff, `python3 scripts/translate_release_notes.py --apply` changes only release bodies; it refuses to overwrite a body changed since the plan was recorded. No tag or APK is replaced. Historical commit SHAs remain unchanged.

The signing job requires the `android-release` environment restricted to main and `ESSENTIALS_RELEASE_CERT_SHA256` set to the verified existing signing certificate fingerprint. Existing repository-level signing secrets remain supported; do not delete, export, or rotate them while there is no verified independent backup. Environment-level secrets can be provisioned later from a trusted offline copy. A build-mode run verifies signing without publishing. See [checklist](PRE_RELEASE_CHECKLIST.md).
