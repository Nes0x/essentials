# Build and release

[Android CI & Release APK](../.github/workflows/fork-release.yml) builds unsigned Release and runs unit tests and Debug in parallel for Android PRs to `main`. Debug feeds the Android 14 emulator. A push to `main` does not build or publish. Check existing runs for the commit before dispatching. Retry failed jobs only.

Use a merge commit to allow reuse for seven days. The manual run checks the second parent's successful same-repository PR run, matching tree and version inputs, Release, Debug and emulator results, and an unexpired artifact. Reuse preserves the build number. A digest mismatch stops signing. Without a qualifying build, including after direct pushes, run a fresh build and tests. Source and notes come from `main`.

Only manual runs on `main` can sign in the protected `android-release` environment. Choose `build` (default) for verification only. Other modes verify a draft first. `draft` leaves it unpublished, `prerelease` and `stable` publish. Never replace a release.

## Release notes

Before dispatching a release, run `python3 scripts/release_notes.py --review` and inspect the linked source diff from the latest first-parent fork release. The comparison includes beta tags, so a stable release after a beta describes only changes since that beta rather than repeating them.

Write curated notes from the actual user-visible code changes, not commit subjects. Consolidate related changes and omit routine maintenance and implementation details. Use non-empty sections in this order, omitting any that do not apply:

```markdown
## New Features
- ...

## Improvements
- ...

## Bug Fixes
- ...

## Performance
- ...

## Breaking Changes
- ...
```

Use natural, professional English exclusively. Do not describe existing behavior as new or include unverified claims. Explain compatibility effects and migration steps when relevant. The workflow dispatch accepts these notes and validates section names, order, non-empty bullets and duplicates before building or signing. This structural check cannot verify factual accuracy or language; review the final wording against the source diff. `build` runs do not publish notes; draft, prerelease and stable runs require them. The workflow creates and verifies a draft before any requested publication.

## Release checklist

- [ ] Verify the exact commit, passing build, tests, emulator and relevant SDK compatibility checks. Review both root READMEs, dependency licenses and English release notes.
- [ ] Inspect the actual source diff since the previous release, including beta releases; curate the English notes and provide them to the workflow before selecting draft, prerelease or stable mode.
- [ ] Preserve upstream tag ancestry and versionName. For another build of the same upstream version keep versionCode. Never lower it. The updater requires a higher FORK_BUILD, including for reused artifacts. Use stable mode only for non-beta versions.
- [ ] Protect the existing signing key and verify `ESSENTIALS_RELEASE_CERT_SHA256` independently. Keep existing repository secrets until an offline backup is verified. Never export or rotate the key during setup.
- [ ] Check the signed APK, package ID, certificate, source bundle, tag and SHA256SUMS.txt against the intended revision. Obtain explicit owner approval before publication.

## Repository settings

Protect main from deletion and force pushes. Require relevant checks while allowing docs-only PRs. Review dependency updates manually, enable private vulnerability reporting and review alerts. Pin Actions by commit, verify downloads and grant minimum permissions.

## Historical descriptions

Preview the recorded translations with `python3 scripts/translate_release_notes.py` and authenticated GitHub CLI. Only after separate approval, `--apply` updates matching release descriptions. It leaves tags and assets intact.
