# Pre-release verification / Kontrola przed publikacją

- [x] First private v1.0 build: 225 unit tests, signing and published asset verification (see security review).
- [ ] Verify CI on the follow-up changes, including regression tests.
- [ ] Manually dispatch the release workflow on the review branch to run the emulator smoke test without signing/publishing.
- [ ] On a real Android device with Tasker and Essentials: install, pair, create/edit components in both editors, save/import/export JSON, test gestures and reboot persistence.
- [ ] Verify that a separate untrusted application cannot receive a token from the editor, issue unauthorized commands, or read package-scoped callbacks. Legacy TAPPED broadcasts are not authenticated; use plugin events for security-sensitive tasks.
- [ ] Resolve dependency licensing and include required notices and corresponding source.
- [ ] Generate and back up the production signing key outside chat/cloud agents; configure the environment secrets and certificate fingerprint. Never commit key material.
- [ ] Verify main-only deployment restrictions, branch protection, review settings where supported, and enable private vulnerability reporting.
- [ ] Rebuild and verify the exact final APK, install it, update the audit, and ensure the published tag matches that source.
- [ ] Owner explicitly chooses to make the repository public.

The current private v1.0 APK is not the final verified public artifact. Do not merge or publish solely on the basis of the earlier green build.
