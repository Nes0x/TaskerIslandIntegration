# Security audit

## Changes for 1.7.0

Credential-bearing editor results now allow the Android-reported callers Tasker, MacroDroid and Automate. Unknown or absent callers cannot save a credential-bearing result. The contract still uses the Tasker/Locale action names. Events use a separate query per host. The secure legacy `TAPPED` callback stays scoped to Tasker. A caller package check does not verify its publisher certificate. Test with authentic installations, check token rotation and revoke access before sharing a device. Never share a saved automation containing a token.

## Historical 1.0 summary

The review and hardening focused on the exported Intent API, Tasker plugin IPC,
callback broadcasts, input validation, saved data, the Essentials SDK boundary,
and release signing. Four medium-severity findings from the initial review were
addressed. The legacy public `TAPPED` broadcast remains spoofable by design;
secure mode limits disclosure by sending authentic callbacks only to Tasker.

This audit covers the first v1.0 release and its follow-up review. Historical results apply only to the revisions tested. Use the [release checklist](docs/RELEASING.md#release-checklist) for each new candidate.

## Verification of the first v1.0 build (2026-12-12)

The private [release workflow](https://github.com/Nes0x/TaskerIslandIntegration/actions/runs/49032976286) on commit `e18ca0fc520f08a9f12015c17aa7a9bf41f93118` completed successfully: 225 unit tests, no errors, failures or skipped unit tests; 22 template variants and 33 Tasker editor routes verified. Release build, signing, configured certificate comparison and release asset byte comparison passed. The emulator job was skipped. These results apply to that commit, not the changes proposed in this review. A real device and separate untrusted-app tests remain outstanding.

The follow-up source review identified that exported Tasker editors returned the generated API token to any activity caller after saving. The proposed changes restrict credential-bearing results to the OS-reported Tasker package, check receiver authorization before parsing Tasker field trees, bound recursive field traversal, and handle malformed extras. The package check is not independent publisher certificate verification; test compatibility with the actual Tasker app. The emulator script now tests rejection and authenticated operation instead of assuming open mode. All proposed changes require fresh CI and device verification.

The [dependency review](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md) identifies GPLv3 distribution obligations for TaskerPluginLibrary. The owner selected GPL-3.0-only for the application; corresponding source and transitive notices still require verification. The owner explicitly chose to retain the existing signing key for compatibility. It was generated in a hosted assistant environment, so exclusive owner custody cannot be guaranteed; keep an encrypted offline backup and monitor for unauthorized use.

## Findings

| # | Severity | Finding | Evidence and remediation | Status |
|---|---|---|---|---|
| 1 | Medium | Exported `SEND` receiver accepted commands without authentication. | `SendReceiver.kt:8-38`; generated 256-bit API token, constant-time comparison, and explicit opt-in for unauthenticated access in `Store.kt:18-49`. | Fixed; dynamic verification not run. |
| 2 | Medium | Exported Tasker plugin receiver accepted commands and queries without authentication. | `PluginProtocol.kt:137-163`; token is checked before execution and attached to new Tasker configurations in `PluginProtocol.kt:30-34`. Token is excluded from Tasker variable substitution in `TaskerFields.kt:12-24`. | Fixed; dynamic verification not run. |
| 3 | Medium | Global `TAPPED` broadcasts disclosed callback data and could be spoofed. | `TaskerEvents.kt:11-25`; in secure mode authentic callbacks are package-scoped to Tasker. Open mode deliberately restores global broadcasts. Any app can still forge the public action, as documented in `DOCS.md:18-21`. | Disclosure mitigated by default; spoofing remains. |
| 4 | Medium | APK signing and publication lacked an explicit approval and certificate boundary. | `.github/workflows/android-release.yml:158-228,281`; signing uses the `android-release` environment, requires configured secrets and an expected certificate SHA-256, verifies the signed APK, and gates publication on successful signing. | Workflow hardened; repository environment and reviewers not verified/configured here. |

No high- or critical-severity vulnerability was confirmed in the performed
source review. This is not a certification: runtime and adversarial device
testing remain outstanding.

## Security changes

- Generate and persist a random 32-byte API token by default. Compare presented
  tokens with `MessageDigest.isEqual`, reject overlong values, and require an
  explicit setting to allow unauthenticated requests.
- Authenticate both the general Intent API and Tasker plugin actions,
  conditions and queries. New plugin configurations receive the current token;
  previously saved configurations must be edited and saved again.
- Restrict authentic callback broadcasts to Tasker by default. Open mode
  intentionally shares callback data with all apps. `TAPPED` remains a public,
  spoofable Android action for compatibility; use the nonce-validated Tasker
  plugin event path when event authenticity is required.
- Centralize request validation and enforce limits on request size, field
  count, schema fields, batch entries and expanded rows. Reject invalid nested
  JSON and preserve existing builder/import/export behavior.
- Disable Android application backup and separate release signing from the
  unsigned build. Pin GitHub Actions to immutable commit SHAs and verify the
  APK certificate against the protected environment's configured fingerprint.

## Review scope and limitations

The review covered the application manifest and exported components, Intent
and plugin entry points, callback handling, builder JSON import/export and
validation, persistence, the pinned Essentials SDK integration, Git history,
dependency declarations, and GitHub Actions. A pattern-based scan of the
available Git history found no credential-like matches; it cannot prove that
the history contains no secrets. The repository owner selected GPL-3.0-only for the application.
Dependency license compatibility and corresponding source, including
the Tasker plugin library, could not be fully verified because dependency
repositories were unreachable.

The public broadcast contract means another app can still send a forged
`pl.nes0x.taskerislandintegration.TAPPED` intent to Tasker. Package-scoping the
authentic outbound broadcast prevents other packages from receiving its data,
but cannot authenticate the sender of a separately forged broadcast to Tasker.
The optional unauthenticated mode intentionally removes API access control and
exposes authentic callback extras to other apps.

The workflow's `android-release` environment only provides an approval boundary
when repository administrators configure required reviewers (where supported by
the GitHub plan), restrict allowed deployment branches to `main`, and set the
expected signing certificate's `ANDROID_RELEASE_CERT_SHA256`. The current
repository's environment settings and secret values have not been independently
verified in this review.

## Historical verification results (pre-release)

These results describe checks performed before the repository reset. They do
not establish that v1.0 has passed CI or that its signed APK is safe to publish.

| Command or check | Historical result |
|---|---|
| `python3 scripts/check_project.py` | **Passed** - Tasker contract, SDK revision, resources, template variants, editor routes and bilingual labels verified. |
| `git diff --check` | **Passed**. |
| Ruby YAML parsing of both workflow files | **Passed**. |
| GitHub Actions reference pin check | **Passed** - references use immutable commit SHAs; this does not establish that each upstream action is safe. |
| `./gradlew --no-daemon --max-workers=2 -PessentialsDir=/tmp/taskerisland-essentials :app:testDebugUnitTest :app:assembleDebug :app:assembleRelease` | **Blocked before task execution** - Gradle could not resolve `com.android.application:9.3.1` from the configured plugin repositories. Unit tests and APK builds did not run. |
| GitHub PR CI unit tests | **Passed** - 225 tests, 0 failures, 0 errors, 0 skipped. The rerun compiled the application and SDK and built the unsigned release APK. |
| GitHub main CI release build | **Passed** - unit tests, unsigned release build and artifact staging passed. |
| Release signing and publication | **Not verified** - historical signing stopped before publication because the expected certificate fingerprint was not configured. Repeat signing and certificate verification for v1.0. |
| Instrumented, integration, untrusted-app and load tests | **Not run** - no emulator/device matrix was dispatched for this release. |
| Final APK analysis | **Partial** - a historical unsigned APK was examined. Signed APK analysis and device verification for v1.0 remain outstanding. |
| GitHub CI / protected release environment | **Build verified** - protected environment provisioning and signing variables require repository-owner permission. |

The regression tests cover token authorization, explicit open-mode behavior,
callback scoping, plugin token propagation, and request validation. Historical
local Gradle execution was blocked by dependency resolution, although historical
GitHub CI passed the unit tests. Repeat them for each release candidate.

## Release blockers and residual risks

1. Run unit tests,
   debug/release builds, lint and the documented emulator/device matrix. Record
   the results and analyze the final release APK before calling the release
   ready.
2. Test the exported receivers from a separate untrusted application, including
   invalid and oversized inputs, unauthorized commands/queries, callback
   visibility and forged `TAPPED` broadcasts. Run bounded load tests on a
   disposable device.
3. Verify the [signing environment](docs/RELEASING.md#release-checklist) and existing certificate without exposing credentials.

4. Confirm third-party copyright attribution and complete dependency license and corresponding source review
   before public distribution.
5. Treat legacy `TAPPED` events as unauthenticated. Integrations requiring
   authenticity should use the Tasker plugin event mechanism; do not enable
   open mode on a device with untrusted apps.
