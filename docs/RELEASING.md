# Build and release policy

Use Actions: Android CI & Release APK tests code and verifies release compilation without publication on pull requests and main pushes. Debug APK is retained briefly only for emulator smoke tests. Documentation & Validation checks the bilingual docs and release-note preview.

Manual dispatch on main defaults to release_mode=build (signed artifact only); draft prepares a verified prerelease draft, prerelease explicitly publishes a test release and stable creates a new stable version tag. Published releases are never replaced. Verify the signed APK, corresponding source bundle, SHA256SUMS.txt, versionCode and commit before publication. Keep the existing protected android-release environment and certificate fingerprint. Never publish without explicit owner approval.

Keep the SDK revision pinned for reproducible builds. Test compatibility against current Essentials separately before updating the pin. Use English Conventional Commits and release notes. Keep English and Polish documentation aligned and preserve historic commit IDs.
