# Maintaining Tasker Island Integration

**English** · [Polski](DEVELOPMENT_GUIDE.pl.md)

[SDK setup and build](../README.md#build) · [Intent reference](../DOCS.md)

## Code and tests

The package is `pl.nes0x.taskerislandintergration` under `app/src/main/java` and `app/src/test/java`.

Folders group code by feature. Preserve component names referenced by the manifest and Tasker profiles. Mirror feature folders under `src/test`.

| Folder | Responsibility | Tests |
|---|---|---|
| `tasker/` | Plugin protocol, editors, SEND and TAPPED | PluginProtocolTest, PluginEditorTest |
| `island/` | Commands, state, gestures and orchestration through IslandBridge | IslandEntriesTest, BriefConfigurationTest |
| `host/` | Binder session, Essentials service and SDK payloads | EssentialsHostTest, BriefInteractionTest |
| `builder/` | Form, rules, field editors and preview | BuilderRulesTest, BuilderMatrixTest, BuilderUiTest |
| `storage/` | Preferences, library and draft recovery | BuilderIntegrationTest, BriefInteractionTest |
| `surface/` | Remote views, buttons and images | ButtonContrastTest, BriefInteractionTest |
| `updates/` | Stable GitHub releases, settings and scheduled notifications | StableReleaseTest, UpdateNotificationsTest |
| `ui/` | Main screen and language | MaterialUiTest, EnglishUiTest |

Approve access on a device and send the Brief buttons template. Check TAPPED in Tasker,
including the button ID and value. Repeat after an in-place update. Test revocation and expiry.

## Tasker and builder contracts in 1.3.0

TaskerBlock defines the stable editor activities; IslandAction is a free-mode builder and IslandQuery uses IslandQueryType. AnyEvent retains its activity identity and adds the optional event_filter. PluginProtocol matches that filter only for AnyEvent, then applies kind/key/ID filters. Preserve the legacy pill-only tap and long-press semantics and unfiltered AnyEvent configurations. PluginIcons and BuilderPresentation provide display-only icons and localized labels; do not write display labels into persisted JSON or bundles. AppAppearance supplies the shared app and plugin palette, independent of configured Island content.

When editing these areas, cover unified and legacy configurations in PluginProtocolTest and step navigation and labels in BuilderUiTest, MaterialUiTest and EnglishUiTest. Keep the public contract and manifest routes intact.

PendingEvents keeps up to 128 events in memory for 60 seconds so multiple profiles can
query the same nonce. Keep event delivery and expiry on the main thread. Bind delayed host
requests to the current Binder handle and recheck entry identity before automatic peek or expand.

## SDK updates

Compare island-sdk and island-sdk-compose with the pinned revision. Review Compose BOM, AGP
and Kotlin after syncing. Update the SHA in both README files and CI in one commit.
Test an existing profile against the previous and new host.

## Automation

Merge code PRs with a merge commit. CI retains the unsigned APK for seven days. A manual run on main looks up the second parent and reuses a successful same-repository PR build only when the Git tree and version inputs match, unit tests and the Android 14 emulator check passed, and the artifact is available. The release keeps the original build number. Missing or expired candidates and direct main changes require a fresh build and tests. A checksum mismatch stops signing. Source archives and release notes always come from main. Workflow-only PRs run configuration checks without compiling Android.

Project checks cover the manifest, actions, templates and documentation. Debug tests run in parallel with unsigned Release assembly. On code PRs and when no matching APK exists, the Debug job also builds the APK for the emulator. Signing waits for Release and the emulator check. Only a manual dispatch on main signs in the protected `android-release`
environment. Configure required reviewers, restrict deployment branches to `main`, and set the
`ANDROID_RELEASE_CERT_SHA256` environment variable to the existing signing certificate fingerprint.
The workflow signs only after emulator verification and when the existing keystore, password and matching fingerprint are present. Build mode never publishes; explicit release modes create and verify a draft first. See [release policy](RELEASING.md). The release includes an APK, source bundle and links to matching source and notices. Release notes show up to 12 changes and a comparison with the previous version tag.
Check runs for the commit before dispatching manually.

```sh
gh run list --commit "$(git rev-parse HEAD)"
```

Retry failed jobs to avoid duplicate releases. Retain the signing key and increase releaseCode and versionName in app/build.gradle.kts in the feature PR. The updater compares stable version names.

## Builder rules and verification

BuilderSchema supplies field types and groups. BuilderState retains edits. BuilderRules.active
controls field visibility and payload inclusion. BuilderRules.errors blocks submission.
BuilderState.warnings provides context. BuilderJson validates a temporary copy before import.
BuilderLibrary uses a separate private preference file. BuilderRecovery keeps images outside the
saved-state bundle. TaskerFields splits dynamic strings from JSON structure for versioned bundles.
PluginProtocol revalidates after replacement. Keep legacy bundle tests when extending the schema.

Compare the current and proposed SDK revisions using config/essentials-sdk.toml as the canonical pin, especially RemoteItemMapper, PayloadValidator and IslandPayload. Run the lightweight project checker locally. Follow [AGENTS.md](../AGENTS.md) for targeted tests and final PR CI. Ensure debug tests, assembly and relevant lint coverage before merging; use a targeted local check or build-only CI for missing coverage rather than duplicating existing checks.
BuilderRulesTest covers dependencies. BuilderMatrixTest iterates kind and field pairs across
host identities. BuilderIntegrationTest covers persistence and Tasker. BuilderUiTest checks the
locked editor, clipboard and small-screen page controls. BriefInteractionTest sends both transports
through a test Binder host and checks the resulting profile variables. Robolectric uses API 34.

### Device test matrix

Repeat for the app and matching plugin blocks. Test original Essentials, verified Nes0x code 76+,
unknown signature and disconnected host. Use a disposable device for commands and expiry.

| Coverage | Procedure and expected result |
|---|---|
| All fields | Iterate GROUPS per kind with absent, explicit, empty, dynamic, invalid and boundary values. Compare active fields with JSON and the published SDK object. |
| Pill | Combine icon, two texts, custom cells, line off, peek, expansion and timer zero. Check two cells and callback order. |
| Brief | Toggle page and header, move pages and buttons, submit input and check callback ID, data and value. |
| Attachment and switch | Change tracks, host support and checked state. Verify one attachment and switch event. |
| Commands | Check each action, blank clear target, invalid batch rollback, merge and expiry. |
| Interchange | Copy, paste and open files in both directions. Check Unicode, quotes, large images, unknown fields, wrong block, cancel and repeat saves. |
| UI | Repeat with Polish and English, light and dark, small display, keyboard, TalkBack, rotation and process recreation. |
| Upgrade | Install over a build signed with the same key. Run existing profiles, edit a copy and verify the old action remains independent. |

Run scripts/test_emulator.sh only on a disposable emulator with the debug APK installed.
Verify both TAPPED and plugin profiles on a device with Tasker. Record these separately from JVM results.

## State and performance

Keep localized, read-only field indexes in ModeSchema. Compute visibility and validation
from the current draft in BuilderRules. Never cache drafts, tokens or user images in the schema.

Keep entry transitions in IslandEntries. Pass the clock value and a loader to publication.
IslandBridge persists all changed kinds together, schedules the next expiry, publishes to the host
and then emits callbacks in order. Preserve live entry identity for delayed peek and expand.
When changing this path, test exact expiry boundaries, repeated publication and mixed kinds.

## Naming

Use Kotlin conventions and spell out the purpose of each name. Use nouns for types
(`IslandConfiguration`, `BuilderRow`), verbs for operations (`setField`, `buildConfiguration`)
and meaningful parameter names (`fieldName`, `fieldValue`, `builderState`). Include units
in durations and dimensions. Keep established format names such as JSON. Preserve Android
component names, SDK overrides, Tasker variables, JSON keys and persisted preference keys.

CI uses the normal Maven Central endpoint first to retain Gradle's cache identity. For recognized transient dependency failures, `scripts/ci_gradle.py` switches to the documented Google Cloud Maven Central mirror, including Robolectric downloads, then makes one final attempt at the original endpoint. Release and debug builds share this policy. Internal PR cache writes are scoped to their merge refs; external forks are read-only. Actual compile/test failures are not retried. The scheduled compatibility run populates the default-branch cache without publishing.
