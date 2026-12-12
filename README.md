# Tasker Island Integration

**English** · [Polski](README.pl.md) · [Field reference](DOCS.md)

[Developer guide](docs/DEVELOPMENT_GUIDE.md) · [Agent instructions](AGENTS.md) · [GPL-3.0 license](LICENSE) · [Third-party notices](THIRD_PARTY_NOTICES.md) · [Security](SECURITY.md)

Use Tasker to show a pill, a Brief card, a player attachment or a settings switch in
Essentials on Android 11 or later. The interface follows Android's language. Select English
or Polish in Android's per-app language settings on Android 13 and later.

[Interactive builder, library and JSON](DOCS.md#interactive-builder)

## Connect

Enable TaskerIslandIntegration in Essentials under **Island → Island apps** and approve access.

## Tasker plugin

In Tasker choose **Task → Add action → Plugin → TaskerIslandIntegration**. Pick a block and tap
the configuration pencil. For a pill, set the key to `battery` and the text to `%BATT%`.
Choose **Next: options**, set **tap** to `callback`, then **Next: export → Save in Tasker**.
Run the task. Reopen its configuration to edit the same entry. You do not need a Send Intent
action. The test button uses the text as typed. Tasker replaces variables when it runs the action.

| Menu | Available blocks |
|---|---|
| Action | Create or update a pill, Brief card, audio attachment or switch. Expand, collapse, show line, remove, clear, batch update, custom JSON |
| Query actions | Is Essentials installed, is connected, get Essentials version, is Nes0x fork, is item active, get active items |
| Profile → Event → Plugin | Pill tap or long press, button, text input, expanded, collapsed, dismissed, expired, page change, switch change, timeout or any island event |
| Profile → State → Plugin | Essentials installed, connected, Nes0x fork installed, item active |

For the battery example, create a **Pill tapped** event with key `battery`. Link a task with
**Alert → Flash** showing `%ti_key %ti_gesture`. Leave filters empty to accept all matching events.
The event variables are `%ti_kind`, `%ti_key`, `%ti_gesture`, `%ti_id`, `%ti_value` and `%ti_data`.
Each event can match multiple profiles. Events are short-lived and require Tasker to be running.

| Variable | Meaning |
|---|---|
| `%ti_kind` | Island item type: `item`, `brief`, `attach` or `option` |
| `%ti_key` | Key identifying the item |
| `%ti_gesture` | Action or gesture that triggered the event |
| `%ti_id` | Button or switch identifier |
| `%ti_value` | Button value, submitted text, page number or switch state |
| `%ti_data` | Custom data attached to the item |

| Query variable | Meaning |
|---|---|
| `%ti_installed` | Whether Essentials is installed |
| `%ti_connected` | Whether the app is connected to Essentials |
| `%ti_version` | Version of Essentials |
| `%ti_isfork` | Whether the installed Essentials version is the Nes0x fork |
| `%ti_active` | Whether the specified item is saved and has not expired |
| `%ti_items()` | Keys of saved island items that have not expired |

Boolean results are `true` or `false`. An active item is not necessarily visible on screen.
Choose a kind to restrict the list or identify an entry with a duplicate key.
A blank kind on Clear removes every kind. Batch takes a JSON array, Custom JSON takes an object.
New plugin configurations substitute nested JSON strings separately. Escape quotes yourself when constructing raw Send Intent text.

The host can consume taps and long presses. Select callback to forward a supported gesture.
Expanded and collapsed events track view creation and disposal. A host recreation can repeat them.
Swipe dismissal and timeout callbacks depend on fork support. Use `callback` in `on_timeout`
to receive the timeout event. Use **Page changed** for navigation within a provider page.
An API token is generated automatically and is required for actions, queries and states.
Tasker plugin configurations include it automatically. For Send Intent, include it as a
`token` extra or top-level JSON field. Remove secrets before sharing a Tasker project.
Enable **Allow unauthenticated API intents** in Settings only for clients that cannot send a
token; this also makes `TAPPED` broadcasts visible to all apps. Existing plugin actions saved
before this change must be edited and saved once to receive the token, or use open mode as a
deliberate compatibility choice.

## Optional Send Intent setup

1. Open **Island → Island apps** in Essentials. Enable **TaskerIslandIntegration** and approve
   the connection. Enable Brief if you want to use cards.
2. Open **Island** in TaskerIslandIntegration to see the detected Essentials version.
   **Settings → Essentials island access** shows the stored certificate and lets you revoke access.
3. In **Builder → Choose a template**, choose **Brief · buttons**. Review the fields, select
   **Next: options** and **Next: export**, then try **Send test to island**.
4. Choose **Copy for Tasker** and add **System → Send Intent** in Tasker.

| Tasker field | Value |
|---|---|
| Action | `pl.nes0x.taskerislandintergration.SEND` |
| Package | `pl.nes0x.taskerislandintergration` |
| Class | `pl.nes0x.taskerislandintergration.SendReceiver` |
| Target | Broadcast Receiver |
| Extra | Paste the copied line including `json:` |

For a simple pill, try the following Extra.

```text
json:{"key":"status","text":"Ready","tap":"callback","expire_s":60}
```

Reuse the same key to replace an item. Send the following Extra to remove it early.

```text
json:{"action":"remove","key":"status"}
```

Include the generated `token` from Settings. Keep tokens out of shared profiles. The new
package installs separately from earlier builds. Update all
intent fields and approve the connection again after migrating.

Use **Brief · pages** to try navigation and **Batch · pill and Brief** to update multiple entries at once.
Under **Settings → App theme**, choose System, Light or Dark.

## Receive events

Create an **Event → System → Intent Received** profile with action
`pl.nes0x.taskerislandintergration.TAPPED`. Use `%kind` and `%key` to identify the item,
`%gesture` for the event, `%id` for a button or switch, `%value` for its value, page number
or text input, and `%data` for your custom data. Keep JSON keys and action names unchanged
when switching languages. Existing user content stays in its original language.

## Essentials compatibility

The original GitHub release and the Nes0x fork can have identical version names and codes.
The app checks the package and signing certificate. Unknown signatures, including local builds,
use the basic feature set. Approval is still required.

- The connected host reports whether it supports audio attachments.
- The Nes0x GitHub signature and version code 76 or newer enable `expanded_timeout_s`,
  `on_timeout` and `on_dismiss`. This assumes later fork versions keep these extensions.
  The SDK has no separate flags for them. Other hosts receive items without these fields.
- `dismissible` enables swipe dismissal independently of the callback.
  `expire_s` removes the saved entry independently of the expansion timer.
- If the island is disconnected, enable the provider in Essentials and check the access panel.
  Stored items are republished when the connection resumes.


## Build

Use JDK 21, Android SDK Platform 37.1 and Build-Tools 36.0.0. Run these commands from the
project root to place the pinned SDK next to the project and run the same debug tests as CI.

```sh
git clone https://github.com/Nes0x/essentials.git ../essentials
git -C ../essentials checkout --detach 96c3ede281758291ae8643021f9a0df7106b1e42
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Skip the Git commands if you already have a compatible checkout. Gradle looks for
`../essentials`, then `../essentials-main`. Override with `-PessentialsDir=/path/to/essentials`.
To update the SDK, `python3 scripts/sync_essentials.py` (Python 3.11+) overwrites the Gradle
configuration and wrapper from `../essentials`. Review the changes and update both README files and CI.

For a signed local build, set `KS_PATH` and `KS_PASS` and run `./gradlew :app:assembleRelease`.
Use the alias `key` and the same password for the key and keystore. Updates require the same
package and signing certificate. Increase `VERSION_CODE` for the next update. Back up profiles
before changing keys and approve access again after reinstalling.

### GitHub Actions releases

**TaskerIslandIntegration · Release APK** runs debug unit tests before building. App and Gradle
changes on main build and test without publishing. To sign and publish, manually run the workflow on main after verifying the review and emulator results. The optional replacement input is only for an existing private v1.0 test release; never use it for an already public release. Documentation changes alone do not trigger this workflow.
Version 1.0 uses tag `v1.0`, file `TaskerIslandIntegration-1.0.apk` and a minimum version code of 1.
For later prereleases, build 42 of version 1.0 uses tag `v1.0-build.42` and file
`TaskerIslandIntegration-1.0-build.42.apk`. The notes include the commit and SHA-256.
CI downloads the published APK and compares it byte for byte with the signed file.
The Actions run number is independent of `VERSION_CODE`.

Configure the `android-release` environment with required reviewers and restrict its deployment
branches to `main`. Set `ANDROID_RELEASE_KEYSTORE_BASE64`, `ANDROID_RELEASE_KEYSTORE_PASSWORD`
and `ANDROID_RELEASE_CERT_SHA256` there (the expected SHA-256 certificate fingerprint).
Keep the previous key for updates. Pull requests always build unsigned APKs. Main also builds
unsigned APKs when all signing values are absent; partial configuration or a fingerprint mismatch
fails. You can set the `VERSION_CODE` variable and run the workflow manually on main.

## License and source

Copyright (c) 2026 Nes0x. TaskerIslandIntegration is distributed under GNU GPL version 3 only, without warranty. See [LICENSE](LICENSE) and [third-party notices and corresponding source information](THIRD_PARTY_NOTICES.md). Essentials SDK retains its upstream MIT license. Source for each APK is identified by its release commit; do not distribute an APK without the corresponding source and required notices.
