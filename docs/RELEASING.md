# Build and release

## Releases with Island Kit

Pin the same reviewed public Island Kit revision as Nesland in config/island-kit.toml. Preserve the existing package ID, Tasker component names and signing certificate. Verify the pinned checkout and regenerate the translation catalog before release.

## Manual CI and releases

[Android CI](../.github/workflows/android.yml) runs static validation and app/Kit unit tests on PRs. It does not assemble or upload APKs, merge PRs, or dispatch a Build. The owner merges manually after reviewing passing tests. A push to main does not start a build.

[Android Release](../.github/workflows/android-release.yml) is manually dispatched on main only. It tests that exact revision, builds an unsigned release, checks package and version, bundles the matching source, and signs only for the explicitly selected modes. Use the same workflow in both apps.

| Mode | Result |
| --- | --- |
| build | Unsigned APK and source artifact; no publication |
| signed-test | Signed APK and source artifact; no publication |
| draft | Verified unpublished release draft |
| prerelease | Verified public prerelease |
| stable | Verified public stable release |

Keep main protected against force-push and deletion. Disable GitHub auto-merge and automated Build dispatch. Keep automatic deletion of already merged branches. Require a passed PR CI gate and review dependency, workflow and security changes manually.

## Release notes

Use the reviewed English [release notes](../RELEASE_NOTES.md) and changelog. Keep user-facing changes concise and explicit. Update the version name, minimum version code, and localized in-app highlights in WhatsNewState.kt and WhatsNew.kt when preparing a release. Previews from scripts/release_notes.py are read-only and optional; the released notes come from the reviewed file.

## Verification

Run the static checks, Kit and app tests and manual build at the end of the phase. Test on a device with original Essentials and Tasker, including installation, pairing, saved profiles, editors, JSON exchange, event filtering, gestures and revoked access. See the [device test matrix](DEVELOPMENT_GUIDE.md#device-test-matrix) and [security audit](../SECURITY_AUDIT.md). Check an in-place upgrade without uninstalling or clearing data.

## Signing and release checklist

- Keep package pl.nes0x.taskerislandintergration and the historical spelling. Increment versionName and releaseCode. The optional repository variable VERSION_CODE can increase the effective version code.
- Store ANDROID_RELEASE_KEYSTORE_BASE64 and ANDROID_RELEASE_KEYSTORE_PASSWORD only in the protected android-release environment on main. Keep the existing key and encrypted offline backup. Verify the SHA-256 certificate fingerprint 620f9a2ddbd8f341fc56d930eb64d721565f3e6fab6530ef8ae6f5496b6cb1a5 against the last stable installed build.
- Maintain the [reviewed corresponding-source archive](third-party/TaskerPluginLibrary-0.4.10-corresponding-source.zip) for the exact TaskerPluginLibrary dependency, including source, scripts, wrapper, license and resources. Review transitive licenses and [notices](../app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md). Record the exact app and Kit revisions.
- Use signed-test first for a private installation test. Verify the signed APK with apksigner and aapt, and compare the certificate and version against the previous release.
- Only publish on explicit approval. Stable uses v<version> and TaskerIslandIntegration-<version>.apk; prereleases and drafts use a numbered build tag. The workflow verifies all three draft assets and never replaces an existing release or tag.

For local signing only, KS_PATH and KS_PASS enable Gradle release signing with alias key. Never store credentials in Git, in logs, or in build artifacts. Debug and Performance use a different key; keep them private.

## PR readiness and Build

Mark a PR ready only when reviewed and finished. Keep Copilot workflow approvals and review the exact tested head. CI never merges or creates an APK. Do not start a release workflow until the owner explicitly requests one.
