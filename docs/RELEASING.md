# Build and release

[Android CI & Release APK](../.github/workflows/android-release.yml) builds unsigned Release and runs unit tests and Debug in parallel for Android PRs to `main`. Debug feeds the Android 14 emulator. A push to `main` does not build or publish. Check existing runs for the commit before dispatching. Retry failed jobs only.

Use a merge commit to allow reuse for seven days. The manual run checks the second parent's successful same-repository PR run, matching tree and version inputs, Release, Debug and emulator results, and an unexpired artifact. Reuse preserves the build number. A digest mismatch stops signing. Without a qualifying build, including after direct pushes, run a fresh build and tests. Source and notes come from `main`.

Only manual runs on `main` can sign in the protected `android-release` environment. Choose `build` (default) for verification only. Other modes verify a draft first. `draft` leaves it unpublished, `prerelease` and `stable` publish. Never replace a release.

## Release checklist

- [ ] Verify the exact commit, passing build, tests, emulator and relevant SDK compatibility checks. Review bilingual user docs, dependency licenses and English release notes.
- [ ] For stable updates increase numeric versionName and releaseCode in the feature PR. The updater checks stable version names. Gradle enforces releaseCode as the floor for VERSION_CODE.
- [ ] Require reviewers and main-only deployment. Protect `ANDROID_RELEASE_KEYSTORE_BASE64` and `ANDROID_RELEASE_KEYSTORE_PASSWORD`, and verify `ANDROID_RELEASE_CERT_SHA256` independently. Retain the existing key and confirm its encrypted offline backup and [custody risk](../SECURITY_AUDIT.md).
- [ ] Test installation, pairing, both editors, JSON exchange, gestures and reboot persistence on a device with Tasker and Essentials. Check [device scenarios](DEVELOPMENT_GUIDE.md#device-test-matrix) and [untrusted caller tests](../SECURITY_AUDIT.md#release-blockers-and-residual-risks). Update the audit for the final APK.
- [ ] Review [notices](../app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md), transitive licenses and complete corresponding source, including the pinned SDK and linked library sources and build scripts.
- [ ] Check the signed APK, package ID, certificate, source bundle, tag and SHA256SUMS.txt against the intended revision. Obtain explicit owner approval before publication.

For local signing only, `KS_PATH` and `KS_PASS` enable `./gradlew :app:assembleRelease` with alias `key` and the same password for key and store. Keep secrets outside Git. Updates require the same package and certificate.

## Repository settings

Protect main from deletion and force pushes. Require relevant checks while allowing docs-only PRs. Review dependency updates manually, enable private vulnerability reporting and review alerts. Pin Actions by commit, verify downloads and grant minimum permissions.

## Historical descriptions

Preview the recorded translations with `python3 scripts/translate_release_notes.py` and authenticated GitHub CLI. Only after separate approval, `--apply` updates matching release descriptions. It leaves tags and assets intact.
