# Pre-release verification / Kontrola przed publikacją

- [x] First private v1.0 build: 225 unit tests, signing and published asset verification (see security review).
- [ ] Verify CI on the follow-up changes, including regression tests.
- [ ] Confirm the automatic PR emulator smoke test passes without signing/publishing.
- [ ] On a real Android device with Tasker and Essentials: install, pair, create/edit components in both editors, save/import/export JSON, test gestures and reboot persistence.
- [ ] Verify that a separate untrusted application cannot receive a token from the editor, issue unauthorized commands, or read package-scoped callbacks. Legacy TAPPED broadcasts are not authenticated; use plugin events for security-sensitive tasks.
- [x] Owner selected GPL-3.0-only; license and initial third-party notices added.
- [ ] Verify matching corresponding source and all required transitive notices before distribution.
- [x] Owner chose to retain the existing signing key; initial private build verified the configured fingerprint.
- [ ] Confirm encrypted offline key backup and accept residual hosted-generation custody risk. Never commit key material.
- [ ] Verify main-only deployment restrictions, branch protection, review settings where supported, and enable private vulnerability reporting.
- [ ] Rebuild and verify the exact final APK, install it, update the audit, and ensure the published tag matches that source.
- [ ] Owner explicitly approves the next release.

The initial v1.0 checks are historical. Re-run checks for every candidate revision and never merge or publish solely on the basis of an earlier green build.
