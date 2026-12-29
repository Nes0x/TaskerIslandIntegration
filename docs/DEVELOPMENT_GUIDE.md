# Maintaining Tasker Island Integration

[Intent reference](../DOCS.md) · [Verification](../AGENTS.md#verification) · [Codex Cloud](CODEX_ENVIRONMENT.md) · [Release checklist](RELEASING.md#release-checklist)

## Build

For local release-like testing, run `./gradlew :app:assemblePerformance`. This non-debuggable variant uses the debug signing certificate and preserves the published package ID. It cannot update a release-signed installation.

Use JDK 21, Python 3.11+, Git and Android command-line tools. From the project root run `bash scripts/setup.sh` to install missing SDK packages and verify the sibling Island Kit checkout. Setup does not build or run tests. Use `bash scripts/verify.sh --check-kit` to check the pinned kit without changing it.

The build consumes `../nesland-island-kit` through Gradle composite build. Set `ISLAND_KIT_DIR` to use an existing alternate checkout. The repository does not clone, reset or modify the kit or the upstream Essentials repository.

Use Material 3 and test dynamic color, dark mode, accessible labels, scalable text and errors in both languages.

## UI defaults

Apply the shared swipe detector to the screen scaffold. Observe consumed presses on buttons and cards, defer to child controls that consume movement, and cancel clicks after horizontal touch slop. Verify the app boundaries separately from Tasker editors, where swipes stay within the editor. Keep the draft first in both preview sizes and measure saved pills before placement. Check the feedback icon and count with increased font size.

[English screenshots](../README.md#screenshots) · [Polish screenshots](../README.pl.md#zrzuty-ekranu). Use the app's Settings, template menu and Content, Options and Export screens as references. Match the same Jetpack Compose Material 3 components in the app and the Tasker editor.

- **Layout:** Reuse the shared builder components from the sibling `island-cards-ui` artifact and the app orchestration in [`Builder.kt`](../app/src/main/java/pl/nes0x/taskerislandintegration/builder/Builder.kt). Group related controls in rounded surfaces, with more space between groups than within a group. Keep basic choices visible and fold advanced options into labeled sections. Match icon fields to other outlined text fields. Use short status text and put optional help beside its control; keep required warnings and confirmations visible.
- **Icons:** Reuse the semantic glyphs in the shared `BuilderPresentation` and Tasker plugin icons for prominent sections, actions and settings routes. Prefer one meaningful Material-style icon per section or action; don't repeat the same glyph on nearby headings or add decorative emoji to form labels. Keep configurable content icons separate: reuse the shared `SymbolPicker` for searchable Material Rounded plus custom symbols or Tasker variables where the payload supports them. Don't reintroduce a separate Emoji tab or replace existing emoji values.
- **Color and preview:** Reuse the shared `AppAppearance` and Material theme roles, not a hardcoded green. Reuse the shared `CustomColorDialog` for theme and supported form colors. The app palette is separate from configured Island content and SDK icon tints. Keep the compact Island preview black, as it is around the camera cutout. `IslandPreviewRenderer` is the kit seam; the app supplies the Essentials-backed implementation. The compact preview stays above the form and expands in place. Its controls are local until the user explicitly confirms a test.
- **Builder feedback:** Put validation, display limitations and operation results in Feedback. Keep field help, correction messages inside an active dialog, and confirmations next to their controls. Use one short, tappable highlight for new important feedback or an operation result, not a repeating animation.
- **Options navigation:** Open a focused page for a section or subgroup with several visible settings. Keep a single setting in its current list. Keep the pinned preview and Feedback available; Back returns to the preceding category or list at the same scroll position.
- **Motion:** Keep editor transitions short. Respect the Reduce motion preference and Android's animation setting; never make a state change depend on an animation finishing. Animate the smallest changing area, with one resize owner per panel. Use stable keys for animated saved rows and remove outgoing controls immediately.
- **Actions and accessibility:** The shared bottom dock always offers **Test** in both editors, including expanded previews and commands without a preview. The preview stays interactive without duplicating or moving the test action. Keep the editor scrollable with the keyboard open and reserve its inset only once. Use simple English and Polish string resources. Give icon-only actions localized accessibility labels and 48 dp touch targets; don't announce decorative icons twice. Verify both editors at a narrow width, with large text and light and dark themes. Use `BuilderUiTest`, `MaterialUiTest` and `EnglishUiTest` for relevant changes; distinguish tests from what you actually saw on a device.

## Code and tests

Use `pl.nes0x.taskerislandintegration` for app implementation and tests; reusable editor and Tasker contracts live in the `pl.nes0x.islandkit` artifacts. The published application ID and the Android entry points in `Components.kt` retain `pl.nes0x.taskerislandintergration` for in-place upgrades, Tasker profiles and Essentials provider grants. Keep the fully qualified component names. SEND and TAPPED use the implementation namespace. Emit one callback per requested event.

App Kotlin subpackages follow feature folders under the application namespace and mirror them under `src/test`. Shared Kit sources remain in their versioned artifacts, while application component names stay in the historical package. See the [refactoring audit](REFACTORING_AUDIT.md) for compatibility checks.

| Folder | Responsibility | Tests |
|---|---|---|
| Island Kit `island-cards-core` (`pl.nes0x.islandkit.cards.*`) | Wire fields, models, JSON, validation, storage, batches and merge rules | ConfigurationJsonTest, CardEntryStoreTest, EntryRulesTest, BriefTapPolicyTest, CompactCellsTest |
| Kit `island-tasker-plugin` | Shared Tasker block/field contracts, substitution and image checks | TaskerFieldsTest, TaskerEventBufferTest, PluginProtocolTest and TaskerProfilesTest |
| `tasker/`, `tasker/editor/` | Host dispatch, queries, filters, profile export, SEND and TAPPED | PluginProtocolTest, PluginEditorTest, TaskerProfilesTest |
| App and shared editor resources | Bilingual labels, local edits, action aliases, import confirmation and validation | LocalizationResourcesTest, TranslationUiTest, LanguagePickerUiTest, BuilderRulesTest |
| `events/` | Tasker-independent notifications, event correlation and filters | BriefInteractionTest, PluginProtocolTest |
| `island/` | Entry transitions, deadline recovery, commands and publication through IslandBridge | IslandEntriesTest, BriefConfigurationTest, BriefInteractionTest |
| `host/` | Binder session, host delivery state and SDK mapping | EssentialsHostTest, BriefInteractionTest, PillTest, BuilderMatrixTest |
| Kit `island-cards-ui` | Shared BuilderLayout, BuilderDock, BuilderPreviewSurface, step history, controls, templates, appearance, image import, feedback and preview contracts | BuilderBackActionTest, BuilderStateTest, BuilderImageSourcesTest, BuilderSwipeTargetTest |
| App `builder/`, `builder/feedback/` | Host integration, storage, orchestration, draft recovery and compatibility | BuilderIntegrationTest, BuilderUiTest, BuilderVisibilityGuidanceTest |
| App `builder/preview/` | Essentials-backed renderer and local host interactions | ReviewSampleTest, PreviewStripTest, BuilderLocalPreviewTest, BuilderStepSwipeTest |
| `storage/` | Preferences, library and draft recovery | BuilderIntegrationTest, BriefInteractionTest |
| `surface/` | Remote views, buttons and images | ButtonContrastTest, BriefInteractionTest |
| `updates/` | Stable GitHub releases, settings and scheduled notifications | StableReleaseTest (including response limits), UpdateNotificationsTest, TranslationUiTest (whole-button hold) |
| Release automation | `scripts/release_notes.py`, `.github/scripts/release_candidate.py` | `test_release_notes.py`, `test_release_candidate.py`. Check [beta and stable ranges, preview, versions and reuse](RELEASING.md). |
| Kit `island-cards-ui` and app `app/` | Shared Compose visuals/theme and Android app entry points | MaterialUiTest, EnglishUiTest, SavedIslandItemsUiTest |

Approve access on a device and send the Brief buttons template. Check TAPPED in Tasker,
including the button ID and value. Repeat after an in-place update. Test revocation and expiry.

## Tasker and builder contracts

AutomationHostsTest in the Kit checks caller eligibility and per-recipient isolation. PluginEditorTest saves from all three supported apps and rejects unknown callers. PluginProtocolTest exercises event lookup across profiles and package-scoped state queries. BriefInteractionTest checks that secure raw callbacks stay scoped to Tasker. Run all four suites when adding a host.

The kit's Tasker block and field contracts define stable action names and variable substitution; app components and `PluginProtocol` remain responsible for host dispatch. IslandAction is a free-mode builder and IslandQuery uses IslandQueryType. AnyEvent retains its activity identity and adds the optional event_filter. PluginProtocol matches that filter only for AnyEvent, then applies kind/key/ID filters. Preserve unfiltered AnyEvent configurations. Kit `PluginIcons`, `BuilderPresentation` and `AppAppearance` provide display-only icons and localized labels; do not write display labels into persisted JSON or bundles. The app supplies its Essentials-backed renderer through `IslandPreviewRenderer`.

When editing these areas, cover current blocks and rejection of removed blocks in PluginProtocolTest and step navigation and labels in BuilderUiTest, MaterialUiTest and EnglishUiTest. Keep the public contract and manifest routes intact.

PendingEvents keeps up to 128 events in memory for 60 seconds so multiple profiles can
query the same nonce. Keep event delivery and expiry on the main thread. Bind delayed host
requests to the current Binder handle and recheck entry identity before automatic peek or expand.

## State and delivery boundaries

CardCommand resolves validated wire values. EntryRules applies ordered batches and uses the page-only Brief tap policy here. EntryLifetime returns live entries, changed lists, expired entries and the next deadline. IslandStore replaces cached entry instances even for an equal update so delayed requests can check identity. IslandBridge dispatches gestures through IslandEvents using CardEventData. TaskerEventBuffer handles nonce expiry and non-consuming reads, with the original 128-entry limit and 60-second lifetime.

HostSession validates the originating handle again on the main thread. A replacement cancels pending display requests and invalidates queued gestures, option changes, host information and disconnects from the previous handle. BriefInteractionTest covers these transitions. The SDK component names, signature checks and AIDL remain unchanged.

## Island Kit updates

TaskerIslandIntegration consumes `../nesland-island-kit` through `includeBuild`; the reviewed revision lives in [config/island-kit.toml](../config/island-kit.toml). `scripts/sync_island_kit.py` verifies all five modules. Set `ISLAND_KIT_DIR` only to an existing checkout. `bash scripts/verify.sh --check-kit` validates the kit pin and artifact coordinates without changing it. Never clone, sync or modify the original `essentials` fork; its MIT source attribution remains in the packaged third-party notices.

For code changes, obey [phase-end verification](../AGENTS.md#verification): do not build, test or start an emulator after individual subtasks. At the end of the whole phase, run the Kit's full test/debug tasks and the Tasker app test/debug tasks; run Nesland checks only when that repository is changed or an artifact is wired into the app. Do not run Release Build except immediately before a release. Use the Gradle Daemon, build cache and incremental compilation; avoid clean builds.

Keep the kit revision and Tasker application/component contracts recorded in the phase completion notes. Test an existing Tasker profile against both the original Essentials host and compatible Nesland where a device is available; record device results separately from unit tests.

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

Repeat for the app and matching plugin blocks. Test original Essentials, an unknown signature and a disconnected host. Use a disposable device for commands and expiry.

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

HostPayloadFactory maps typed entries to the SDK for both preview and publication. Pill.Builder resolves standard and custom cells, line inheritance, gestures and timeouts. The Kit resolves compact cells with the adapter’s image renderer. BriefInteractionTest checks replacement of a visible item by a line-only item and missing images. On a device, try both updates with the same key, then send an explicit dot and confirm that only the requested dot appears. Remote content is loaded by surface key on demand.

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

CI uses the normal Maven Central endpoint first to retain Gradle's cache identity. For recognized transient dependency failures, `scripts/ci_gradle.py` switches to the documented Google Cloud Maven Central mirror, including Robolectric downloads, then makes one final attempt at the original endpoint. Release and debug builds share this policy. Internal PR cache writes are scoped to their merge refs; external forks are read-only. Actual compile/test failures are not retried. CI checks the pinned Island Kit revision and does not fetch or build a host application.

## Language selection

Keep app-specific translations in `app/src/main/res` and shared editor translations in Island Kit. The app and Kit resources feed the same Android build and translation catalog. The additional languages include machine-assisted translations and can benefit from native speaker review.

Settings uses the shared Kit catalog, region icons and localized search terms. LocalizedActivity delegates to Android app locales from API 33 and applies a private activity configuration on APIs 30 to 32. The main and plugin activities share this base. Keep language tags outside profile JSON. Check LanguagePickerUiTest and SharedLocaleResourcesTest, then verify recreation with a partially edited draft on both API paths.

Both activities mount the Island Kit TranslationHost in IslandTheme. The app supplies its settings entry and source repository identity. Both apps export a JSON file and open [the shared Island Kit translation inbox](https://github.com/Nes0x/nesland-island-kit/tree/main/translations/contributions). Submit the file in one PR; the maintainer routes it to the correct app or Kit after conflict and placeholder validation. Existing local edits are retained, and old edits can be reviewed and saved again before exporting. Run `python ../nesland-island-kit/scripts/generate_translation_catalog.py .` from the app checkout after changing strings. Commit the generated catalog, locale coverage and resource keep file together. Resolve display labels through the shared UI helpers. Do not feed translated strings into commands, credentials, profile XML or SDK payloads.

## English and Polish resources

Reference shared field labels through the core R class and shared controls through the UI R class. Keep Essentials-specific instructions, delivery feedback and exported task names in the app. Preserve %ti_ outputs and wire identifiers.
