# Build and release

[Android CI & Release APK](../.github/workflows/android-release.yml) builds unsigned Release and runs unit tests and Debug in parallel for Android PRs to `main`. Debug feeds the Android 14 emulator. A push to `main` does not build or publish. Check existing runs for the commit before dispatching. Retry failed jobs only.

Use a merge commit to allow reuse for seven days. The manual run checks the second parent's successful same-repository PR run, matching tree and version inputs, Release, Debug and emulator results, and an unexpired artifact. Reuse preserves the build number. A digest mismatch stops signing. Without a qualifying build, including after direct pushes, run a fresh build and tests. Source and notes come from `main`.

Only manual runs on `main` can sign in the protected `android-release` environment. Choose `build` (default) for verification only. Other modes validate the curated notes before signing and verify a draft before publication. `draft` leaves it unpublished, `prerelease` and `stable` publish. Never replace a release.

## Release checklist

- [ ] Compare the actual first-parent code diff with the most recent release, then update the current version entry in `CHANGELOG.md` with only the user-visible changes since that release. Use concise English and the non-empty sections `New Features`, `Improvements`, `Bug Fixes`, `Performance` and `Breaking Changes`; omit internal maintenance, duplicate details and empty sections. Explain compatibility changes and migration steps. The release workflow validates and previews these notes before signing; `build` mode does not publish.
- [ ] Verify the exact commit, passing build, tests, emulator and relevant SDK compatibility checks. Review both root READMEs, dependency licenses and the validated English release notes.
- [ ] For stable updates increase numeric versionName and releaseCode in the feature PR. The updater checks stable version names. Gradle enforces releaseCode as the floor for VERSION_CODE.
- [ ] Require reviewers and main-only deployment. Protect `ANDROID_RELEASE_KEYSTORE_BASE64` and `ANDROID_RELEASE_KEYSTORE_PASSWORD`, and verify `ANDROID_RELEASE_CERT_SHA256` independently. Retain the existing key and confirm its encrypted offline backup and [custody risk](../SECURITY_AUDIT.md).
- [ ] Test installation, pairing, both editors, JSON exchange, gestures and reboot persistence on a device with Tasker and Essentials. Check [device scenarios](DEVELOPMENT_GUIDE.md#device-test-matrix) and [untrusted caller tests](../SECURITY_AUDIT.md#release-blockers-and-residual-risks). Update the audit for the final APK.
- [ ] Review [notices](../app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md), transitive licenses and complete corresponding source, including the pinned SDK and linked library sources and build scripts.
- [ ] Check the signed APK, package ID, certificate, source bundle, tag and SHA256SUMS.txt against the intended revision. Obtain explicit owner approval before publication.

For local signing only, `KS_PATH` and `KS_PASS` enable `./gradlew :app:assembleRelease` with alias `key` and the same password for key and store. Keep secrets outside Git. Updates require the same package and certificate.

## Repository settings

Protect main from deletion and force pushes. Require relevant checks while allowing docs-only PRs. Review dependency updates manually, enable private vulnerability reporting and review alerts. Pin Actions by commit, verify downloads and grant minimum permissions.

## Historical descriptions

If a stable release uses the exact commit already announced in a beta, the workflow reports that there are no additional user-facing changes instead of repeating the beta notes. For a changed stable commit, document only the new differences. Preview notes without publishing with `python3 scripts/release_notes.py --mode build`; historical description translations remain a separate, explicitly approved operation via `scripts/translate_release_notes.py`.
