# Tasker Island Integration

**English** · [Polski](README.pl.md)

Show a battery reading from Tasker next to your camera, or put a few buttons on a Brief card. You can have Tasker run a different task when you tap each button.

Essentials draws the Island. Tasker decides what to show and what happens when you tap. This add-on connects the two.

[Project site and examples](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=en#demo) · [Full reference](DOCS.md)

## What's new in 1.5.0

The app and the Tasker editor are easier to navigate. Settings are grouped by purpose, templates are easier to find, and you can check what an element will look like before adding it.

- Preview Tasker variables with sample data, or choose **Send anyway** to try their literal names on the Island.
- Start from an example. The battery and charging templates can also save a ready-to-import Tasker profile.
- Search Material icons in the builder, including expanded headers. Choose custom colors for the app and for fields that accept them.
- Updated for Essentials 23.0, including wide and square layouts in Brief.

### Updating from before 1.4.1

**If you use older Tasker blocks, back up your profiles and [replace those blocks before updating](DOCS.md#updating-existing-profiles).** After updating you won't be able to run or edit the old blocks. Profiles that already use the current plugin blocks don't need that step.

If you set up **Send Intent** or **Intent Received** yourself, [update the SEND and TAPPED action names](DOCS.md#send-and-receive) if you still use the old spelling. Change only **Action**. Keep **Package**, **Class**, extras and your token as they are. Don't share your token.

<details>
<summary>Exact values for manual intents</summary>

| Old action | New action |
| --- | --- |
| `pl.nes0x.taskerislandintergration.SEND` | `pl.nes0x.taskerislandintegration.SEND` |
| `pl.nes0x.taskerislandintergration.TAPPED` | `pl.nes0x.taskerislandintegration.TAPPED` |

Leave **Package** as `pl.nes0x.taskerislandintergration`. For Send Intent, leave **Class** as `pl.nes0x.taskerislandintergration.SendReceiver`.

</details>

<details>
<summary>Tasker plugin menus</summary>

<table>
  <tr>
    <th>Actions</th>
    <th>Events</th>
    <th>States</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/tasker-actions.png" alt="Actions" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/tasker-events.png" alt="Events" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/tasker-states.png" alt="States" width="220"></td>
  </tr>
</table>

</details>

## Requirements and installation

You'll need Android 11 or later and a version of Essentials that supports Island apps. For the steps below, you'll also need Tasker.

1. [Download the APK](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest) and install it.
2. In Essentials, open **Island → Island apps**, enable **TaskerIslandIntegration** and approve access. Turn on Brief only if you want to use cards there.
3. Open Tasker Island Integration and check the connection on the **Island** screen.

## Tasker plugin

### Quick start: show your battery level

1. In Tasker, create a task and add **Plugin → TaskerIslandIntegration → Island action**.
2. Open the action's settings with the pencil icon and choose **Pill**. Set **Item ID** to `battery` and enter `%BATT%` as the text.
3. Go to **Next: options → Next: export → Save in Tasker** and run the task. Run it again to refresh the same pill. Tasker fills in `%BATT%` when the task runs.

To make it interactive, set the pill's tap action to **Send event**. Then create a Tasker profile with **Island event**, select **Tap** and filter it to the pill with ID `battery`. Link any task you want to run on tap. [More about events and filters](DOCS.md#tasker-plugin).

Choose **Start with a template** in the editor for a ready-to-edit example. Phone battery uses a built-in Tasker variable. Room temperature and the next departure use data supplied by your own profile. [How Brief card shapes work](DOCS.md#brief-cards).

In either editor, **Check before adding** opens a preview above the main export button. If the action uses variables, the preview shows sample data. Use **Send anyway** to send text variables as written, such as `%BATT%`, instead of the sample values. Options that need a real number, setting or action still require Tasker. Save and run the task to see the real values.

Tap the icon field to search the full Material Rounded catalog or enter your own symbol in **Custom**. The export screen keeps the preview, events, and JSON in separate sections.

The **Tasker profiles** tab in the template picker saves sample battery and charging profiles for [import in Tasker](DOCS.md#sample-tasker-profiles).

## Screenshots

### Island in action

<table>
  <tr>
    <th>Compact pill</th>
    <th>Expanded view</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/island-compact.png" alt="Live stream pill" width="380"></td>
    <td align="center" valign="top"><img src="screenshots/Screenshot_20261213-002326.Tasker%20Island%20Integration~2.jpg" alt="Expanded view" width="380"></td>
  </tr>
</table>

<details>
<summary>App and builder</summary>

<table>
  <tr>
    <th>Island</th>
    <th>Templates</th>
    <th>Settings</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/en-island.png" alt="Island" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/en-templates.png" alt="Templates" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/en-settings.png" alt="Settings" width="220"></td>
  </tr>
</table>

<table>
  <tr>
    <th>Basics</th>
    <th>Options</th>
    <th>Export and preview</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/en-basics.png" alt="Basics" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/en-options.png" alt="Options" width="220"></td>
    <td align="center" valign="top"><img src="screenshots/en-export.png" alt="Export and preview" width="220"></td>
  </tr>
</table>

</details>

## Interactive builder and configuration library

You can use the builder in the app or in Tasker. You can try a layout, save it to reuse later or import a configuration from JSON. When testing, use a new item ID so you don't replace something you already use.

Can't see the item? Open **Can't see the item?** in the app and check the Essentials settings it points to. **Sent** means the app sent the request; it doesn't mean Essentials displayed it. [Builder guide](DOCS.md#interactive-builder) · [Delivery results](DOCS.md#delivery-and-sdk-limits)

## Essentials compatibility

You can keep a compatible version of the original Essentials for basic use. Audio attachments need a host that supports them. Some options, such as running a task when you swipe a card away or when its expanded view times out, require the [Nes0x version of Essentials](https://github.com/Nes0x/essentials). [Compatibility details](DOCS.md#island-sdk-compatibility)

Check for new versions in **Settings → Updates**. Background checks are optional.


Choose the app’s color scheme under **Settings → Appearance**, independently of light or dark mode. Choose a preset or any custom color. In the editor, supported color fields accept custom colors, HEX codes or Tasker variables. [How app colors and Essentials tints differ](DOCS.md#colors-and-appearance).

## About this project

I built this for myself while learning to work with Codex and GitHub Copilot. I put it on GitHub in case it saves someone else the same work. If something doesn't work, [open an issue](https://github.com/Nes0x/TaskerIslandIntegration/issues) and tell me what you tried.

[Release history](CHANGELOG.md) · [Build guide](docs/DEVELOPMENT_GUIDE.md#build) · [Send Intent and JSON reference](DOCS.md#send-and-receive) · [Security policy](SECURITY.md)

Releases include the corresponding source archive and SHA-256 checksums.

[GPL-3.0-only](LICENSE) · [Third-party notices and corresponding source](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md) · [PR checks and Build](docs/RELEASING.md#pr-readiness-and-build)
