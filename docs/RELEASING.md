# Build and release

[Android CI & Release APK](../.github/workflows/fork-release.yml) groups all applicable checks for PRs to `main`. Pushes never publish. Only a manual run on `main` can sign in the protected `android-release` environment. Check existing runs for the commit first and retry failed jobs only.

| `release_mode` | Notes start after | Result |
| --- | --- | --- |
| `build` (default) | Latest published release | Signed artifact and preview only. The summary also shows the stable scope when different. |
| `draft` | Latest published release | Verified, unpublished prerelease draft |
| `prerelease` | Latest published release, including a beta | Verified draft, then a public beta |
| `stable` | Latest published stable release | Verified draft, then a public stable release covering all intervening betas |

## Release notes

Do not add new entries to the historical backfill. Fix the source PR description for lasting corrections; use the workflow override only for a single run.

In each PR description, use this format or write `None` under `## Release notes` for internal work. Documentation & Validation checks the section on PR creation and edits.

```markdown
## Release notes

### Improvements
- Choose how long each alert stays visible.

### Bug Fixes
- Keep the selected timer when you reopen settings.
```

Use only applicable headings in order — New Features, Improvements, Bug Fixes, Performance, Breaking Changes. Use one concise English bullet per user-visible change, up to 240 characters. Check the actual behavior, group related changes and explain any required migration. Omit development details, titles, references and links.

With full history, tags and an authenticated GitHub CLI, run `python3 scripts/release_notes.py --mode build` for a read-only preview. The generator matches merged PRs targeting main by merge SHA on the first-parent history. It reads published GitHub Releases, including their prerelease flag, and ignores drafts, unrelated tags and side branches. Before the first release in a channel it considers the full history. A stable promotion on the same commit still includes the beta changes.

The generator groups bullets and removes duplicates across PRs regardless of case, punctuation or spacing. It never uses commit subjects or PR titles. A range containing only internal changes reports “No new user-facing changes.” Dependabot updates without a section are treated as internal. The temporary `config/legacy-pr-notes.json` supplies reviewed text for PRs merged before this template. Delete it after the first stable release covering them.

Review the summary against the linked diff. Language and formatting checks cannot establish meaning, translation quality or factual accuracy. Missing PRs, direct commits and malformed sections appear in the preview and block release modes. Correct the PR body or supply a complete English replacement in `release_notes` using `##` category headings, without the outer heading. Use real newlines or literal `\n`. The replacement applies only to that run. Preview it with `build` first. The summary contains the comparison link and diagnostics. The signed artifact contains `release-notes.md`.

## Verification and reuse

- `plan` runs static checks and resolves the Gradle version and build number. Keep the workflow path to preserve run numbering.
- `release` builds an unsigned APK in parallel with `debug` unit tests and Debug assembly. `emulator` smoke-tests Debug on Android 14. The temporary `android-emulator-apk` expires after one day. Unit and compatibility XML reports are retained for seven days.
- Use merge commits for reuse. The second parent must match a successful same-repository PR run with passing release, debug and emulator jobs. The seven-day `verified-apk-<tree>-<code>` must match the merged tree and effective Android version code. Reuse preserves the PR build number and requires it to exceed earlier numbered tags. Otherwise CI builds and tests again. A SHA-256 mismatch stops the run. Source and notes always come from the selected main revision.
- Gradle and Robolectric caches are separate from tested artifacts. External PRs read caches only. Internal PR writes stay on their merge ref. Main can refresh shared caches. Only recognized transient download failures get retries.
- `sign` checks the package and version before signing and verifies the certificate. `android-release-unsigned` and `android-release-signed` expire after seven days. `publish` checks main, creates a draft and compares all three downloaded assets byte for byte before any requested publication. Never replace existing tags or releases.

Keep upstream ancestry, `versionName` and the Android `versionCode` for repeat builds of that upstream version. Never lower the code. Stable requires a numeric version name. The updater uses a strictly increasing `FORK_BUILD`, the tag `fork-v<version>-build.<number>` and the asset `Essentials-<version>-build.<number>.apk` for both channels.

## Release checklist

- [ ] Verify the exact commit, passing build, tests, emulator and relevant SDK compatibility checks. Review both root READMEs, dependency licenses and English release notes.
- [ ] Protect the existing signing key and verify `ESSENTIALS_RELEASE_CERT_SHA256` independently. Keep existing repository secrets until an offline backup is verified. Never export or rotate the key during setup.
- [ ] Check the signed APK, package ID, certificate, source bundle, tag and SHA256SUMS.txt against the intended revision. Obtain explicit owner approval before publication.

## Repository settings

Protect main from deletion and force pushes. Require relevant checks while allowing docs-only PRs. Review dependency updates manually, enable private vulnerability reporting and review alerts. Pin Actions by commit, verify downloads and grant minimum permissions.

## Builds after merging

Eligible app PRs from the owner or Copilot merge only after the terminal CI gate passes. Workflow, repository policy, dependency, signing, security, and other protected changes still require manual review. A skipped merge is explained in the workflow summary.

- Build on main reconciles the latest revision after a direct main push or the completion of auto-merge. It compares Android build inputs against the last successful or pending Build, so documentation-only changes and duplicate signals do not recompile the app. It does not depend on the PR author, labels, or merge method.
- An automatic dispatch is always Build. GitHub snapshots the latest main when it accepts the request; this can include a concurrent push. A later reconciliation coalesces onto the latest revision. Build and manually requested publishing have separate concurrency groups. No automatic dispatch can publish a release.
- GitHub's automatic branch deletion stays enabled. After an automatic merge, the same job also deletes the verified merged branch if GitHub left it behind and no open PR still uses it. The exact commit is required, so a branch that moved is not deleted.

## PR readiness and Build

The author or authorized client marks a complete change Ready for review. Drafts run scope, documentation, security and the PR gate. Android builds, emulator tests and SDK compatibility checks wait until the PR is ready. The Ready event evaluates the entire merge diff, even when the head commit is unchanged. Subsequent pushes to a ready PR use the same path filters. A former draft must pass fresh checks after the latest Ready event. Explicit drafts and manual-review exclusions are never promoted by CI. GitHub may separately require approval to run workflows on Copilot cloud-agent PRs; keep that security control.

Documentation and security are jobs in the same PR workflow as the applicable Android and SDK compatibility tests. PR documentation runs the release-hygiene scan once, while Security validates the Essentials wrapper before either Android build can invoke it. A standalone rebuild validates the wrapper in its planner; the compatibility and Copilot setup jobs each use Gradle setup’s built-in validation for their own checkouts, including the separate Tasker wrapper. Only completion of that workflow can trigger Auto-merge after CI. The terminal PR CI gate fails if any applicable job fails or is unexpectedly skipped, and is re-evaluated when failed jobs are retried. The exact head, latest Ready event, other checks and review rules are still verified before merge.

If a workflow-token merge leaves the branch behind, only the verified merged ref is removed with an exact lease.

Editing a PR body runs only the release-note validator, not Android CI. If the original PR CI failed on notes, fix the body and re-run the failed jobs: a retry reads the current PR body. Before an automatic merge, the latest body is checked again. Drafts are promoted only by the author or an authorized client that knows the work is finished; a green run is not evidence that a draft is ready.
