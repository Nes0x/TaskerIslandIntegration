# Build and release

## First release with Island Kit

Pin the same reviewed Kit 1.0.0 commit as Nesland in config/island-kit.toml. While staging privately, use a read-only Kit deploy key through the ISLAND_KIT_DEPLOY_KEY Actions secret; preserve the public production repository and signing environment. Run the strict Kit check, regenerate the translation catalog, then run the checks below. Read [1.7.0 notes](../RELEASE_NOTES.md). Use version code 12 or a higher unused code if required by the last signed APK. Preserve the existing certificate and historical application ID. Check an in-place upgrade, all three editors, event filtering and revoked access on original Essentials. Only distribute TaskerIslandIntegration-1.7.0.apk with source for both checkouts. Never distribute Performance.

Verify the signed APK with `apksigner verify --verbose --print-certs` and `aapt2 dump badging`. The public 1.6.0 APK has code 10, package `pl.nes0x.taskerislandintergration` and certificate SHA-256 `620f9a2ddbd8f341fc56d930eb64d721565f3e6fab6530ef8ae6f5496b6cb1a5`. Preserve the historical spelling. Debug and Performance use a different key. Test the production upgrade without uninstalling 1.6.0 or clearing saved profiles.

Before distribution, inspect the generated source bundle. Include the exact [TaskerPluginLibrary 0.4.10 sources](https://repo.maven.apache.org/maven2/com/joaomgcd/taskerpluginlibrary/0.4.10/taskerpluginlibrary-0.4.10-sources.jar) together with the GPL license, resources, [matching build files](https://github.com/joaomgcd/TaskerPluginSample/tree/5e16316f66516008abbb86431f29dba6c494cc8e) and wrapper. Keep the 32 published Kotlin and Java files byte-for-byte intact. The release workflow verifies and includes the [reviewed corresponding-source archive](third-party/TaskerPluginLibrary-0.4.10-corresponding-source.zip) alongside the source JAR and POM. When the dependency version changes, review and replace the archive and its checksum before distribution.

Private staging runs its separate [read-only CI](../.github/workflows/staging-ci.yml), with pinned Kit access, unit tests and unsigned APK assembly. The production dispatcher, auto-merge and signing flow remain production-only.

[Android CI & Release APK](../.github/workflows/android-release.yml) groups all applicable checks for PRs to `main`. Pushes never publish. Only a manual run on `main` can sign in the protected `android-release` environment. Check existing runs for the commit first and retry failed jobs only.

| `release_mode` | Notes start after | Result |
| --- | --- | --- |
| `build` (default) | Latest published release | Unsigned artifact and preview only. Signing requires an explicit draft, prerelease or stable dispatch. The summary also shows the stable scope when different. |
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

Use only applicable headings in order - New Features, Improvements, Bug Fixes, Performance, Breaking Changes. Use one concise English bullet per user-visible change, up to 240 characters. Check the actual behavior, group related changes and explain any required migration. Omit development details, titles, references and links.

With full history, tags and an authenticated GitHub CLI, run `python3 scripts/release_notes.py --mode build` for a read-only preview. The generator matches merged PRs targeting main by merge SHA on the first-parent history. It reads published GitHub Releases, including their prerelease flag, and ignores drafts, unrelated tags and side branches. Before the first release in a channel it considers the full history. A stable promotion on the same commit still includes the beta changes.

The generator groups bullets and removes duplicates across PRs regardless of case, punctuation or spacing. It never uses commit subjects or PR titles. A range containing only internal changes reports “No new user-facing changes.” Dependabot updates without a section are treated as internal. The temporary `config/legacy-pr-notes.json` supplies reviewed text for PRs merged before this template. Delete it after the first stable release covering them.

Review the summary against the linked diff. Language and formatting checks cannot establish meaning, translation quality or factual accuracy. Missing PRs, direct commits and malformed sections appear in the preview and block release modes. Correct the PR body or supply a complete English replacement in `release_notes` using `##` category headings, without the outer heading. Use real newlines or literal `\n`. The replacement applies only to that run. Preview it with `build` first. The summary contains the comparison link and diagnostics. The signed artifact contains `release-notes.md`.

## In-app release highlights

Update the release name, minimum version code, and localized highlights in `WhatsNewState.kt`, `WhatsNew.kt`, and `whats_new_strings.xml` when preparing a release with a What's new screen. The screen does not use build numbers alone: development builds can override the numerical version without changing the displayed release. Only installed releases with matching bundled highlights can show the screen.

## Verification and reuse

- `plan` resolves the version, build number and APK reuse. PR static checks run in Documentation; a dispatched Build runs them in `plan` if no tested APK is reused. Keep the workflow path to preserve run numbering.
- `release` builds an unsigned APK in parallel with `debug` unit tests and Debug and Performance assembly. `emulator` smoke-tests Debug on Android 14. The temporary `android-emulator-apk` expires after one day. Unit and compatibility XML reports are retained for seven days.
- Use merge commits for PR reuse. The second parent must match a successful same-repository PR run with passing release, debug, emulator and PR gate jobs. If it does not match, a previous full Build at the exact same main commit may be reused instead. An APK is only reusable when the tree, Android version code and checksum match, and its build number is newer than earlier numbered tags. Otherwise CI builds and tests again. Source and notes come from the selected main revision, even when it reuses an APK.
- An app PR validates its Gradle wrapper once in Security and runs the hygiene scan in Documentation. A manual or scheduled standalone check still performs its own validations. For the companion compatibility job, identical pinned and current SDK inputs are covered by the pinned Android checks; a different or unknown SDK runs the full separate compatibility check. Scheduled and manual compatibility runs still execute the requested SDK checks.
- In PR CI, Debug builds the base APK separately for the emulator upgrade test when the SDK configuration is byte-identical. This is a different APK, not a second build of the current code.
- Gradle and Robolectric caches are separate from tested artifacts. External PRs read caches only. Internal PR writes stay on their merge ref. Main can refresh shared caches. Only recognized transient download failures get retries.
- `sign` checks the package and version before signing and verifies the certificate. `android-release-unsigned` and `android-release-signed` expire after seven days. `publish` checks main, creates a draft and compares all three downloaded assets byte for byte before any requested publication. Never replace existing tags or releases.

Keep numeric Tasker version names. Increase both `versionName` and `releaseCode` for stable updates. The effective code is the greater of `releaseCode` and the optional repository variable `VERSION_CODE`. Keep that floor at least as high as any distributed APK. Betas use `v<version>-build.<number>`. Stable uses `v<version>` and `TaskerIslandIntegration-<version>.apk` for the updater. Use the clean SDK pin and include corresponding source and notices.

## Release checklist

- [ ] Verify the exact commit, passing build, tests, emulator and relevant SDK compatibility checks. Review both root READMEs, dependency licenses and the validated English release notes.
- [ ] Require reviewers and main-only deployment. Protect `ANDROID_RELEASE_KEYSTORE_BASE64` and `ANDROID_RELEASE_KEYSTORE_PASSWORD`, and verify `ANDROID_RELEASE_CERT_SHA256` independently. Retain the existing key and confirm its encrypted offline backup and [custody risk](../SECURITY_AUDIT.md).
- [ ] Test installation, pairing, both editors, JSON exchange, gestures and reboot persistence on a device with Tasker and Essentials. Check [device scenarios](DEVELOPMENT_GUIDE.md#device-test-matrix) and [untrusted caller tests](../SECURITY_AUDIT.md#release-blockers-and-residual-risks). Update the audit for the final APK.
- [ ] Review [notices](../app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md), transitive licenses and complete corresponding source, including the pinned SDK and linked library sources and build scripts.
- [ ] Check the signed APK, package ID, certificate, source bundle, tag and SHA256SUMS.txt against the intended revision. Obtain explicit owner approval before publication.

For local signing only, `KS_PATH` and `KS_PASS` enable `./gradlew :app:assembleRelease` with alias `key` and the same password for key and store. Keep secrets outside Git. Updates require the same package and certificate.

## Repository settings

Protect main from deletion and force pushes. Require relevant checks while allowing docs-only PRs. Review dependency updates manually, enable private vulnerability reporting and review alerts. Pin Actions by commit, verify downloads and grant minimum permissions.

## Builds after merging

Eligible app PRs from the owner or Copilot merge only after the terminal CI gate passes. Workflow, repository policy, dependency, signing, security, and other protected changes still require manual review. A skipped merge is explained in the workflow summary.

- Build on main reconciles the latest revision after a direct main push or the completion of auto-merge. It compares Android build inputs against the last successful or pending Build, so documentation-only changes and duplicate signals do not recompile the app. It does not depend on the PR author, labels, or merge method.
- An automatic dispatch is always Build. GitHub snapshots the latest main when it accepts the request; this can include a concurrent push. A later reconciliation coalesces onto the latest revision. Build and manually requested publishing have separate concurrency groups. No automatic dispatch can publish a release.
- GitHub's automatic branch deletion stays enabled. After an automatic merge, the same job also deletes the verified merged branch if GitHub left it behind and no open PR still uses it. The exact commit is required, so a branch that moved is not deleted.

## PR readiness and Build

The author or authorized client marks a complete change Ready for review. Drafts run scope, documentation, security and the PR gate. Android builds, emulator tests and SDK compatibility checks wait until the PR is ready. The Ready event evaluates the entire merge diff, even when the head commit is unchanged. Subsequent pushes to a ready PR use the same path filters. A former draft must pass fresh checks after the latest Ready event. Explicit drafts and manual-review exclusions are never promoted by CI. GitHub may separately require approval to run workflows on Copilot cloud-agent PRs; keep that security control.

Documentation and security are jobs in the same PR workflow as the applicable Android and SDK compatibility tests. Only completion of that workflow can trigger Auto-merge after CI. The terminal PR CI gate fails if any applicable job fails or is unexpectedly skipped, and is re-evaluated when failed jobs are retried. The exact head, latest Ready event, other checks and review rules are still verified before merge.

If a workflow-token merge leaves the branch behind, only the verified merged ref is removed with an exact lease.

Editing a PR body runs only the release-note validator, not Android CI. If the original PR CI failed on notes, fix the body and re-run the failed jobs: a retry reads the current PR body. Before an automatic merge, the latest body is checked again. Drafts are promoted only by the author or an authorized client that knows the work is finished; a green run is not evidence that a draft is ready.
