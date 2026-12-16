# Build and release

[Android CI & Release APK](../.github/workflows/fork-release.yml) builds unsigned Release and runs unit tests and Debug in parallel for Android PRs to `main`. Debug feeds the Android 14 emulator. A push to `main` does not build or publish. Check existing runs for the commit before dispatching. Retry failed jobs only.

Use a merge commit to allow reuse for seven days. The manual run checks the second parent's successful same-repository PR run, matching tree and version inputs, Release, Debug and emulator results, and an unexpired artifact. Reuse preserves the build number. A digest mismatch stops signing. Without a qualifying build, including after direct pushes, run a fresh build and tests. Source and notes come from `main`.

Only manual runs on `main` can sign in the protected `android-release` environment. Choose `build` (default) for verification only. Other modes verify a draft first. `draft` leaves it unpublished, `prerelease` and `stable` publish. Never replace a release.

## Release checklist

- [ ] Verify the exact commit, passing build, tests, emulator and relevant SDK compatibility checks. Review bilingual user docs, dependency licenses and English release notes.
- [ ] Preserve upstream tag ancestry and versionName. For another build of the same upstream version keep versionCode. Never lower it. The updater requires a higher FORK_BUILD, including for reused artifacts. Use stable mode only for non-beta versions.
- [ ] Protect the existing signing key and verify `ESSENTIALS_RELEASE_CERT_SHA256` independently. Keep existing repository secrets until an offline backup is verified. Never export or rotate the key during setup.
- [ ] Check the signed APK, package ID, certificate, source bundle, tag and SHA256SUMS.txt against the intended revision. Obtain explicit owner approval before publication.

## Repository settings

Protect main from deletion and force pushes. Require relevant checks while allowing docs-only PRs. Review dependency updates manually, enable private vulnerability reporting and review alerts. Pin Actions by commit, verify downloads and grant minimum permissions.

## Historical descriptions

Preview the recorded translations with `python3 scripts/translate_release_notes.py` and authenticated GitHub CLI. Only after separate approval, `--apply` updates matching release descriptions. It leaves tags and assets intact.
