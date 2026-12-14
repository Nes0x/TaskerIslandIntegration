# Tasker Island Integration

**English** · [Polski](README.pl.md)

**Bring your Android automations to the Essentials Island.** Create dynamic indicators, interactive cards and controls using Tasker or another app that can send Android broadcast intents.

Tasker Island Integration is a bridge, not a standalone Dynamic Island replacement. [Essentials](https://github.com/Nes0x/essentials) displays the Island and Brief; this app supplies the content and can send interactions back to Tasker.

[Project showcase](https://nes0x.github.io/EssentialsProjects/?lang=en#projects) · [Example use cases](https://nes0x.github.io/EssentialsProjects/?lang=en#demo) · [Download APK](https://github.com/Nes0x/TaskerIslandIntegration/releases) · [Full documentation](DOCS.md) · [Report an issue](https://github.com/Nes0x/TaskerIslandIntegration/issues)

## What's new in 1.3.0

- **Island action** replaces the need to select a separate block for each component or command.
- **Get information** combines six status and entry queries into one action.
- **Island event** lets you select a specific event or listen to all events, with optional kind, key and ID filters.
- Older actions and events are marked **(legacy)** and remain available for existing Tasker profiles. No migration is required.
- The builder has clearer labels, component descriptions, icons, clickable steps and step-by-step Back navigation. The app and plugin share the new green theme.

[Full changelog](CHANGELOG.md) · [Tasker event reference and migration guide](DOCS.md#tasker-plugin-13)

## Screenshots

The galleries below show the interface from before 1.3.0; the current menus and appearance differ.

### Island in action

<table>
  <tr>
    <th>Compact pill</th>
    <th>Expanded view with buttons</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002340.Tasker%20Island%20Integration~2.jpg" alt="Compact pill" width="160"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002326.Tasker%20Island%20Integration~2.jpg" alt="Expanded view with buttons" width="380"></td>
  </tr>
</table>

### App interface

<table>
  <tr>
    <th>Island status</th>
    <th>Settings</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002116.Tasker%20Island%20Integration.png" alt="Island status" width="240"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002139.Tasker%20Island%20Integration.png" alt="Settings" width="240"></td>
  </tr>
</table>

### Interactive builder

<table>
  <tr>
    <th>Builder — Basics</th>
    <th>Builder — Options</th>
    <th>Builder — Export and preview</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002127.Tasker%20Island%20Integration.png" alt="Builder — Basics" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002147.Tasker%20Island%20Integration.png" alt="Builder — Options" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002156.Tasker%20Island%20Integration.png" alt="Builder — Export and preview" width="220"></td>
  </tr>
</table>

### Tasker plugin

<table>
  <tr>
    <th>Tasker plugin — Actions</th>
    <th>Tasker plugin — Events</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002254.Tasker.png" alt="Tasker plugin — Actions" width="240"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002230.Tasker.png" alt="Tasker plugin — Events" width="240"></td>
  </tr>
</table>

## What can you do with it?

| Component | What it does | Example use |
| --- | --- | --- |
| Island pill | Compact text and icons, a line and optional expanded content | Battery level, automation status or progress |
| Brief card | A card with an optional interactive page | Daily plan or quick-action buttons |
| Audio attachment | Extra content below the media player on a compatible host | Media-related controls |
| Settings switch | A toggle in Essentials that can report changes | Turn an automation on or off |

These are examples of what you can configure, not built-in automations.

- Build configurations in a graphical editor, with fields and actions that adapt to the selected component and its settings.
- Add supported buttons, text input, progress indicators, images or multiple pages to expanded content.
- Use Tasker variables to update content dynamically. React to supported gestures, buttons and other events with Tasker profiles.
- Update or remove entries by key, set expiry times and publish several entries in a batch.
- Save and reuse configurations in a local library, or import and export JSON.
- Use English or Polish and choose a forest-green dark (default), light or system theme shared with the Tasker editor. Island, Builder and Settings have separate destinations; the navigation bar is hidden while building. Settings open in focused categories. The app theme does not change the colors of your configured Island content.

## Requirements and installation

- Android 11 or later.
- Essentials with Island provider support. The original host and the [Nes0x fork](https://github.com/Nes0x/essentials) have different capabilities; see [Essentials compatibility](#essentials-compatibility).
- Tasker for the native plugin and its events/states. Tasker is not required for sending API commands from another compatible Android app.

1. Download the APK from [Releases](https://github.com/Nes0x/TaskerIslandIntegration/releases) and install it. Android may ask you to allow installation from that source.
2. In Essentials, open **Island → Island apps**, enable **TaskerIslandIntegration** and approve access. Enable Brief if you intend to use cards.
3. Open TaskerIslandIntegration. The **Island** screen shows the detected Essentials version. Check **Settings → Essentials connection** if the connection needs attention.

The app follows the Android language, with English as fallback. On Android 13 and later, you can select English or Polish in Android's per-app language settings.

## Tasker plugin

### Quick start: show your battery level

1. In Tasker, create a task and choose **Add action → Plugin → TaskerIslandIntegration**.
2. Select **Island action (recommended)**, open its configuration (pencil icon) and choose Pill.
3. Set the key to `battery` and text to `%BATT%`.
4. Choose **Next: options**, set the tap action to **Send event** (`callback` in JSON), then choose **Next: export → Save in Tasker**.
5. Run the task. The pill displays the battery value supplied by Tasker. Run it again to update the same entry.

No separate Send Intent action is needed. The test button uses the text as typed; Tasker resolves variables when the task runs.

**Make the pill interactive:** create a profile using **Event → Plugin → TaskerIslandIntegration → Island event (recommended)**, choose **Tap**, set kind to pill and key to `battery`. Link a task with **Alert → Flash** containing `%ti_key %ti_gesture`. Tap the pill to trigger the configured task when the host forwards the gesture.

### Available Tasker blocks

| Tasker menu | Available functionality |
| --- | --- |
| Action | Island action (recommended): create/update a component or choose Command; Custom JSON for advanced configurations |
| Query actions | Get information (recommended): choose installation, connection, version, fork, active entry or list of active entries |
| Profile → Event → Plugin | Island event (recommended): choose an event type and optional entry filters |
| Profile → State → Plugin | Essentials installed, connected, Nes0x fork installed, entry active |

<details>
<summary>Tasker event and query variables</summary>

| Event variable | Meaning |
| --- | --- |
| `%ti_kind` | Entry type: `item`, `brief`, `attach` or `option` |
| `%ti_key` | Entry key |
| `%ti_gesture` | Event or gesture |
| `%ti_id` | Button or switch identifier |
| `%ti_value` | Button value, submitted text, page number or switch state |
| `%ti_data` | Custom data attached to the entry |

| Query variable | Meaning |
| --- | --- |
| `%ti_installed` | Essentials is installed |
| `%ti_connected` | Connected to Essentials |
| `%ti_version` | Essentials version |
| `%ti_isfork` | Installed Essentials is the Nes0x fork |
| `%ti_active` | Entry is saved and has not expired |
| `%ti_items()` | Keys of saved, unexpired entries |

Older individual creation, command and query actions are marked (legacy). Existing tasks keep their original blocks and result variables. Use the recommended actions for new tasks; Custom JSON and profile states remain separate. Icons identify components, commands, events and queries in Tasker and the editors.

Boolean results are `true` or `false`. An active entry is not necessarily visible. Choose a kind to restrict a query or distinguish identical keys. Choose an event type in Island event, or leave it at Any event. Empty entry filters match any entry; multiple profiles may match. Older event blocks are marked (legacy) and continue to work, including existing Any island event profiles. Do not duplicate an existing profile unless you want both tasks to run. Events are short-lived and require Tasker to be running.

Clear without a kind removes every kind. Batch accepts a JSON array; Custom JSON accepts an object. New plugin configurations substitute nested JSON strings separately.

</details>

## Interactive builder and configuration library

The standalone app and the graphical Tasker plugin editor share the builder. The standalone builder and recommended Island action let you choose the component or command in Basics. Older dedicated blocks keep their original selection.

- **Basics:** choose a component or template, enter its key and main content.
- **Options:** configure relevant appearance, interactions and lifetime. Commands go directly to Export.
- **Export:** inspect the simulated preview, send a real test after confirmation, copy JSON or a Send Intent Extra, or save the action in Tasker when editing the plugin.
- **Library:** save named local copies, load, update, rename, duplicate or delete them. You can also load saved Island entries. Library operations do not publish anything; Tasker saves a separate configuration snapshot.
- **JSON:** paste or open a UTF-8 file, review/import it, copy or save the resulting configuration. Unsupported fields are reported during import. Tokens are omitted from builder exports and the library.

Tap a step in the step bar to jump to it. Android Back returns to the previous applicable step; from Basics it returns to Island or exits the Tasker editor. Commands skip Options. The draft stays intact while navigating; export and testing still require valid fields.

Try templates such as **Brief · buttons**, **Brief · pages** or **Batch · pill and Brief**. Preview is a simulation; host layout, timing and media state can differ. Tests publish real changes, so use disposable keys and run variable-based tests in Tasker.

[Detailed builder guide and field rules](DOCS.md#interactive-builder)

## Send Intent API (optional)

You can also control the integration from Tasker without the plugin, or from another Android app capable of sending broadcast intents. Configure **System → Send Intent** in Tasker as follows:

| Field | Value |
| --- | --- |
| Action | `pl.nes0x.taskerislandintergration.SEND` |
| Package | `pl.nes0x.taskerislandintergration` |
| Class | `pl.nes0x.taskerislandintergration.SendReceiver` |
| Target | Broadcast Receiver |
| Extra | A `json:` Extra and a separate `token:` Extra |

Example: display a status pill for 60 seconds.

```text
json:{"key":"status","text":"Ready","tap":"callback","expire_s":60}
```

Add the actual API token from Settings as a separate Extra (`token:YOUR_TOKEN`, replacing the placeholder), or as the top-level JSON field `token`. Reuse the same key to replace the entry, or remove it early:

```text
json:{"action":"remove","key":"status"}
```

Include the token in both requests. For manually constructed JSON, escape quotes correctly.

To receive callbacks in Tasker using intents, create **Event → System → Intent Received** with action `pl.nes0x.taskerislandintergration.TAPPED`. Its variables are `%kind`, `%key`, `%gesture`, `%id`, `%value` and `%data` (without the `ti_` prefix).

[Full Intent API, JSON fields, commands and examples](DOCS.md)

## Essentials compatibility

The original Essentials and the Nes0x fork can have identical version names and codes. The app identifies the host using its package and signing certificate. Unknown signatures, including local builds, use the basic feature set.

| Capability | Requirement |
| --- | --- |
| Basic Island integration | Compatible Essentials host and approved access |
| Audio attachments | Host advertises audio attachment support |
| Expanded timer and timeout action (`expanded_timeout_s`, `on_timeout`) | Recognized Nes0x fork, version code 76 or newer (starting with 22.1-beta.3) |
| Swipe dismissal callback (`on_dismiss`) | Same fork requirement |

Later fork versions are assumed to retain these extensions; the SDK provides no separate flags for them. Unsupported fields are omitted on other hosts. Swipe dismissal itself (`dismissible`) and saved-entry expiry (`expire_s`) are separate features.

The host can consume taps and long presses. Select `callback` to forward supported gestures. Expanded/collapsed events track view creation/disposal and may repeat on recreation. Use `on_timeout:callback` for timeout events and Page changed for navigation within a provider page.

## Security and troubleshooting

- The app generates an API token automatically. Actions, queries and states require it by default. Tasker plugin configurations include it automatically; older configurations saved before authentication need to be opened and saved again.
- Do not share the token, private Tasker profiles or other secrets. Secure-mode callbacks are scoped to Tasker, but another app can spoof the public `TAPPED` action. Do not treat callbacks alone as proof of authenticity.
- Enable **Allow unauthenticated API intents** only as a deliberate compatibility choice. It permits tokenless requests and makes authentic callback broadcasts readable by other apps.
- If the Island is disconnected, check that the provider is enabled and approved in Essentials. Stored entries are republished when the connection resumes. Access can be revoked in the app's Settings.
- If migrating from an older package, update the Intent Action, Package, Class and callback action and approve access again. The new package installs separately.

[Security policy](SECURITY.md) · [Security review and limitations](SECURITY_AUDIT.md)

## About this project

I originally created Tasker Island Integration for my own use. I built it with the help of AI because I wanted to learn how AI coding agents work, how to collaborate with them and how to develop an Android app using them. What started as a private learning project became something I thought other people might find useful, so I decided to make it public.

Feedback, bug reports and suggestions are welcome through [GitHub Issues](https://github.com/Nes0x/TaskerIslandIntegration/issues). Please report security issues privately as described in the security policy.

## Documentation for developers

[Developer guide](docs/DEVELOPMENT_GUIDE.md) · [Agent instructions](AGENTS.md) · [Pre-release checklist](docs/PRE_RELEASE_CHECKLIST.md)

## Build

Use JDK 21, Android SDK Platform 37.1 and Build-Tools 36.0.0. Run these commands from the
project root to place the pinned SDK next to the project and run the same debug tests as CI.

```sh
git clone https://github.com/Nes0x/essentials.git ../essentials
git -C ../essentials checkout --detach f36b8da97bd64a51fd5eada2ac8f703ecb0eebc6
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

**TaskerIslandIntegration · Android CI & Release APK** runs debug unit tests and release compilation. Code pull requests and develop pushes build and test without publishing; main pushes do not start an Android build. Manually run the workflow on main in build mode (default) to sign without publishing, or explicitly select draft, prerelease or stable after review. Published releases are never replaced. See [release policy](docs/RELEASING.md). Documentation changes alone do not trigger this workflow.
Version 1.0 uses tag `v1.0`, file `TaskerIslandIntegration-1.0.apk` and a minimum version code of 1.
For later prereleases, build 42 of version 1.0 uses tag `v1.0-build.42` and file
`TaskerIslandIntegration-1.0-build.42.apk`. The notes include the commit and SHA-256.
CI downloads the published APK and compares it byte for byte with the signed file.
The Actions run number is independent of `VERSION_CODE`.

Configure the `android-release` environment with required reviewers and restrict its deployment
branches to `main`. Set `ANDROID_RELEASE_KEYSTORE_BASE64`, `ANDROID_RELEASE_KEYSTORE_PASSWORD`
and `ANDROID_RELEASE_CERT_SHA256` there (the expected SHA-256 certificate fingerprint).
Keep the previous key for updates. Pull requests with code changes build unsigned APKs. Documentation-only changes use the separate documentation workflow. Manual release builds on main require the existing signing configuration; missing values or a fingerprint mismatch fail. You can set the `VERSION_CODE` variable and run the workflow manually on main.

## License and source

Copyright (c) 2026 Nes0x. TaskerIslandIntegration is distributed under GNU GPL version 3 only, without warranty. See [LICENSE](LICENSE) and [third-party notices and corresponding source information](THIRD_PARTY_NOTICES.md). Essentials SDK retains its upstream MIT license. Source for each APK is identified by its release commit; do not distribute an APK without the corresponding source and required notices.

## App updates

Open **Settings → Updates** to check the latest stable GitHub release or enable daily notifications.
Background checks are off by default. Allow notifications on Android 13 and later. Android may defer
checks until a network is available. Each new version triggers one notification. Tap it to review
the release, download the APK and confirm installation over the existing app. Checks send no Tasker
profiles, API tokens or Island data to GitHub.
