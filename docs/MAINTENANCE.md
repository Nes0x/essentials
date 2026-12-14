# Repository maintenance / Utrzymanie repozytorium

## Repository settings (owner/admin)

- Protect main against force pushes and deletion; require relevant PR checks without deadlocking documentation-only changes. Test the rule against an actual PR before enforcing it.
- Enable deletion of merged branches; review unmerged branches and preserve migration history.
- Enable private vulnerability reporting, security advisories and available dependency alerts.
- Keep the signing environment restricted to main and configure the independently verified certificate fingerprint. Never expose or rotate the current key.
- Review upstream-only workflows before disabling them in the fork. Do not copy upstream translation or issue automation to the companion.
- Review dependency and drift alerts; apply changes through PRs. Never enable automatic dependency merging or APK publishing.

## Product validation

Preserve current Android version support, permission behavior and package identity. Validate target SDK upgrades, R8/shrinking, lint enforcement and cache changes independently. Verify UI accessibility, colors, navigation, intents and SDK compatibility on real devices; do not make behavior changes solely to match configuration.
