# Maintaining Tasker Island Integration

[Intent reference](../DOCS.md) · [Verification](../AGENTS.md#verification) · [Codex Cloud](CODEX_ENVIRONMENT.md) · [Release checklist](RELEASING.md#release-checklist)

## Build

Use JDK 21, Python 3.11+, Git and Android command-line tools. From the project root run `bash scripts/setup.sh --build-cache` once. It prepares the [pinned SDK](../config/essentials-sdk.toml), installs missing SDK packages, runs tests and builds Debug. With the toolchain already installed, prepare just the SDK with `bash scripts/verify.sh --prepare-sdk`.

Setup defaults to `../essentials` outside Codex Cloud. If this path already contains another revision or local SDK edits, export `ESSENTIALS_DIR` pointing to a separate checkout before setup. Never reset an existing checkout. Pass `-PessentialsDir="$ESSENTIALS_DIR"` to direct Gradle calls for custom paths.

Use Material 3 and test dynamic color, dark mode, accessible labels, scalable text and errors in both languages.

## UI defaults

Apply the shared swipe detector to the screen scaffold. Observe consumed presses on buttons and cards, defer to child controls that consume movement, and cancel clicks after horizontal touch slop. Verify the app boundaries separately from Tasker editors, where swipes stay within the editor. Keep the draft first in both preview sizes and measure saved pills before placement. Check the feedback icon and count with increased font size.

[English screenshots](../README.md#screenshots) · [Polish screenshots](../README.pl.md#zrzuty-ekranu). Use the app's Settings, template menu and Basics, Options and Export screens as references. Match the same Jetpack Compose Material 3 components in the app and the Tasker editor.

- **Layout:** Reuse [the shared builder](../app/src/main/java/pl/nes0x/taskerislandintegration/builder/Builder.kt) and [field editors](../app/src/main/java/pl/nes0x/taskerislandintegration/builder/FieldEditor.kt). Group related controls in rounded surfaces, with more space between groups than within a group. Keep basic choices visible and fold advanced options into labeled sections. Match icon fields to other outlined text fields. Use short status text and put optional help beside its control; keep required warnings and confirmations visible.
- **Icons:** Reuse the semantic glyphs in [`BuilderPresentation`](../app/src/main/java/pl/nes0x/taskerislandintegration/builder/BuilderPresentation.kt) or existing plugin icons for prominent sections, actions and settings routes. Prefer one meaningful Material-style icon per section or action; don't repeat the same glyph on nearby headings or add decorative emoji to form labels. Keep configurable content icons separate: reuse [`SymbolPicker`](../app/src/main/java/pl/nes0x/taskerislandintegration/builder/SymbolPicker.kt) for searchable Material Rounded plus custom symbols or Tasker variables where the payload supports them. Don't reintroduce a separate Emoji tab or replace existing emoji values.
- **Color and preview:** Reuse [`AppAppearance`](../app/src/main/java/pl/nes0x/taskerislandintegration/ui/AppAppearance.kt) and Material theme roles, not a hardcoded green. Reuse [`CustomColorDialog`](../app/src/main/java/pl/nes0x/taskerislandintegration/ui/CustomColorDialog.kt) for theme and supported form colors. The app palette is separate from Essentials and its SDK icon tints. Keep the compact Island preview black, as it is around the camera cutout. The compact preview stays above the form and expands in place. Its controls are local until the user explicitly confirms a test.
- **Builder feedback:** Put validation, display limitations and operation results in Feedback. Keep field help, correction messages inside an active dialog, and confirmations next to their controls. Use one short, tappable highlight for new important feedback or an operation result, not a repeating animation.
- **Options navigation:** Open a focused page for a section or subgroup with several visible settings. Keep a single setting in its current list. Keep the pinned preview and Feedback available; Back returns to the preceding category or list at the same scroll position.
- **Motion:** Keep editor transitions short. Respect the Reduce motion preference and Android's animation setting; never make a state change depend on an animation finishing. Animate the smallest changing area, with one resize owner per panel. Use stable keys for animated saved rows and remove outgoing controls immediately.
- **Actions and accessibility:** Keep **Check before adding** in the expanded preview bar in both editors, or directly in the top navigation for a command without a preview. Keep the editor scrollable with the keyboard open and reserve its inset only once. Use simple English and Polish string resources. Give icon-only actions localized accessibility labels and 48 dp touch targets; don't announce decorative icons twice. Verify both editors at a narrow width, with large text and light and dark themes. Use `BuilderUiTest`, `MaterialUiTest` and `EnglishUiTest` for relevant changes; distinguish tests from what you actually saw on a device.

## Code and tests

Use `pl.nes0x.taskerislandintegration` for the namespace, implementation and tests. The published application ID and the Android entry points in `Components.kt` retain `pl.nes0x.taskerislandintergration` for in-place upgrades, Tasker profiles and Essentials provider grants. Keep the fully qualified component names. From 1.4.1, SEND and TAPPED use the corrected namespace exclusively. Emit one callback per requested event.

Kotlin subpackages follow feature folders under the application namespace. Mirror feature folders under `src/test`. Keep the manifest and Tasker component names stable. See the [refactoring audit](REFACTORING_AUDIT.md) for compatibility checks.

| Folder | Responsibility | Tests |
|---|---|---|
| `configuration/` | Wire fields, aliases, sizes, images, rows, buttons and JSON | ConfigurationJsonTest, MaterialIconPngTest |
| `configuration/validation/` | Schema, field policies, scalar, list, batch and runtime checks | BuilderRulesTest, BuilderMatrixTest |
| `tasker/`, `tasker/editor/` | Plugin bundles, queries, filters, profile export, SEND and TAPPED | PluginProtocolTest, PluginEditorTest, TaskerProfilesTest |
| `island/`, `island/model/` | Typed display models, entry transitions, commands and publication through IslandBridge | PillTest, IslandEntriesTest, BriefConfigurationTest |
| `host/` | Binder session, Essentials service and SDK payloads | EssentialsHostTest, BriefInteractionTest |
| `builder/`, `builder/feedback/` | Shared editor, draft import, navigation and feedback | BuilderIntegrationTest, BuilderUiTest, BuilderVisibilityGuidanceTest |
| `builder/preview/` | Local gestures, sample values and compact layout | ReviewSampleTest, PreviewStripTest, BuilderLocalPreviewTest |
| `storage/` | Preferences, library and draft recovery | BuilderIntegrationTest, BriefInteractionTest |
| `surface/` | Remote views, buttons and images | ButtonContrastTest, BriefInteractionTest |
| `updates/` | Stable GitHub releases, settings and scheduled notifications | StableReleaseTest, UpdateNotificationsTest |
| Release automation | `scripts/release_notes.py`, `.github/scripts/release_candidate.py` | `test_release_notes.py`, `test_release_candidate.py`. Check [beta and stable ranges, preview, versions and reuse](RELEASING.md). |
| `ui/`, `ui/settings/` | App navigation, saved entries, settings and language | MaterialUiTest, EnglishUiTest, SavedIslandItemsUiTest |

Approve access on a device and send the Brief buttons template. Check TAPPED in Tasker,
including the button ID and value. Repeat after an in-place update. Test revocation and expiry.

## Tasker and builder contracts

TaskerBlock defines the stable editor activities; IslandAction is a free-mode builder and IslandQuery uses IslandQueryType. AnyEvent retains its activity identity and adds the optional event_filter. PluginProtocol matches that filter only for AnyEvent, then applies kind/key/ID filters. Preserve unfiltered AnyEvent configurations. See the [migration table](../DOCS.md#updating-existing-profiles) for removed blocks. PluginIcons and BuilderPresentation provide display-only icons and localized labels; do not write display labels into persisted JSON or bundles. AppAppearance supplies the shared app and plugin palette, independent of configured Island content.

When editing these areas, cover current blocks and rejection of removed blocks in PluginProtocolTest and step navigation and labels in BuilderUiTest, MaterialUiTest and EnglishUiTest. Keep the public contract and manifest routes intact.

PendingEvents keeps up to 128 events in memory for 60 seconds so multiple profiles can
query the same nonce. Keep event delivery and expiry on the main thread. Bind delayed host
requests to the current Binder handle and recheck entry identity before automatic peek or expand.

## SDK updates

Use [config/essentials-sdk.toml](../config/essentials-sdk.toml) for normal builds. `python3 scripts/sync_essentials.py` compares the checked-out revision, catalogs, compile SDK and wrapper without writing files. Review both SDK modules, especially IslandPayload, RemoteItemMapper and PayloadValidator. Update the pin, matching source links in the Intent reference and the packaged notices together. Keep the companion's own catalog, wrapper and Android support policy.

[Compatibility Tests](../.github/workflows/compatibility.yml) uses the pinned SDK on pull requests and current Essentials on scheduled or manual runs. For coordinated manual runs select the companion branch and pass `companion_ref`. To test a different SDK locally use separate sibling checkouts and run:

```bash
./gradlew -PessentialsDir=../essentials :app:testDebugUnitTest :app:assembleRelease
```

Record both SHAs and test an existing profile on the previous and new hosts. Use the clean pin for release verification.

## Builder rules and verification

BuilderSchema supplies field types and groups. BuilderState retains edits. BuilderRules.active
controls field visibility and payload inclusion. BuilderRules.errors blocks submission.
BuilderState.warnings provides context. ConfigurationJson reads and writes the wire format. ListValidator checks a private copy before import. ConfigurationValidator checks scalar fields and BatchValidator verifies complete batches.
BuilderLibrary uses a separate private preference file. BuilderRecovery keeps images outside the
saved-state bundle. TaskerFields splits dynamic strings from JSON structure for versioned bundles.
PluginProtocol revalidates after replacement. Keep legacy bundle tests when extending the schema.

BuilderRulesTest covers dependencies. BuilderMatrixTest iterates kind and field pairs across
host identities. BuilderIntegrationTest covers persistence and Tasker. BuilderUiTest checks the
Island action editor, clipboard and small-screen page controls. BriefInteractionTest sends both transports
through a test Binder host and checks the resulting profile variables. Robolectric uses API 34.

### First use and command feedback

A first-time user can start a draft without Essentials. The home screen distinguishes a missing installation, outstanding approval, unverifiable approval and a disconnected session. None of these states identifies a specific missing Android permission. Review shows whether a test adds, replaces or removes entries. The result separates the local change from the request to Essentials. The remaining uncertainty is whether and why the host displayed it. See [delivery and SDK limits](../DOCS.md#delivery-and-sdk-limits).

Check FeedbackTest for conflicts, replacement scope and settings links, EnglishUiTest for offline review, MaterialUiTest for cancelling a clear, BriefInteractionTest for transport errors and cancellation, and PluginProtocolTest for Tasker outputs. On a device, also return from each settings shortcut, reconnect, check the current list and verify that a missed one-time request is never replayed.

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
| Interchange | Copy, paste and open files in both directions. Check Unicode, quotes, large images, unknown fields, cancel and repeat saves. |
| UI | Repeat with Polish and English, light and dark, small display, keyboard, TalkBack, rotation and process recreation. |
| Upgrade | Install over a build signed with the same key. Run existing profiles, edit a copy and verify the old action remains independent. |

Run scripts/test_emulator.sh only on a disposable emulator with the debug APK installed.
For an upgrade test, install the previous debug build first and pass the new APK path as the first argument. The script checks that a stored entry survives and that its original token still authorizes removal.
Verify both TAPPED and plugin profiles on a device with Tasker. Record these separately from JVM results.

## Data flow

SEND and plugin input keep their original field names until validation. CommandExecutor applies validated commands. IslandEntries resolves partial updates and deadlines. IslandBridge publishes the current feed and emits callbacks. A HostSession connection owns its pending requests and active Brief page. Changing capabilities on the same connection preserves valid requests. Replacing the Binder cancels them.

HostPayloadFactory maps typed entries to the SDK for both preview and publication. Pill.Builder resolves standard and custom cells, line inheritance, gestures and timeouts. Bitmap decoding happens in the adapter so a failed image can yield its slot to the next text. Remote content is loaded by surface key on demand.

ConfigurationJson uses strict Gson parsing for complete input documents and the Android JSON tree for editable fields. It accepts legacy arrays from string extras. Private list storage preserves string fields and absolute expiry. Public export preserves unchanged scalar types, restores nested arrays and strips credentials and private deadlines. See the [architecture rules](../AGENTS.md#architecture).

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

## CI dependency resolution

CI uses the normal Maven Central endpoint first to retain Gradle's cache identity. For recognized transient dependency failures, `scripts/ci_gradle.py` switches to the documented Google Cloud Maven Central mirror, including Robolectric downloads, then makes one final attempt at the original endpoint. Release and debug builds share this policy. Internal PR cache writes are scoped to their merge refs; external forks are read-only. Actual compile/test failures are not retried. The scheduled compatibility run populates the default-branch cache without publishing.
