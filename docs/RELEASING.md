# Build and release policy

Use Actions: Android CI & Release APK tests code and verifies release compilation without publication on code pull requests to main. Main pushes do not start an Android build; verify direct main changes with manual build-only mode if not publishing. Debug APK is retained briefly only for emulator smoke tests. Documentation & Validation checks the bilingual docs and release-note preview.

Manual dispatch on main defaults to release_mode=build (signed artifact only); draft prepares a verified prerelease draft, prerelease explicitly publishes a test release and stable creates a new stable version tag. Published releases are never replaced. Verify the signed APK, corresponding source bundle, SHA256SUMS.txt, versionCode and commit before publication. Keep the existing protected android-release environment and certificate fingerprint. Never publish without explicit owner approval.

Keep the SDK revision pinned in `config/essentials-sdk.toml` for reproducible builds. Compatibility Tests checks current Essentials on a schedule, SDK-related PRs and on demand; update the pin only after review. Use English Conventional Commits and release notes. Keep English and Polish documentation aligned and preserve historic commit IDs.

Merge code PRs with a merge commit. CI retains the unsigned APK for seven days. A manual run on main looks up the second parent and reuses a successful same-repository PR build only when the Git tree and version inputs match, unit tests and the Android 14 emulator check passed, and the artifact is available. The release keeps the original build number. Missing or expired candidates and direct main changes require a fresh build and tests. A checksum mismatch stops signing. Source archives and release notes always come from main. Workflow-only PRs run configuration checks without compiling Android.

For a stable release, prepare the new numeric versionName and releaseCode in the feature PR. The updater compares stable version names. Keep the pinned Essentials SDK revision in the source bundle.

## Historical descriptions

Run `python3 scripts/translate_release_notes.py` with authenticated GitHub CLI to preview the exact English-only changes to existing releases. After reviewing the diff, `python3 scripts/translate_release_notes.py --apply` changes only release bodies; it refuses to overwrite a body changed since the plan was recorded. No tag or APK is replaced. Historical commit SHAs remain unchanged.

Follow [ecosystem standards](ECOSYSTEM_STANDARDS.md) and [compatibility guidance](COMPATIBILITY.md).
