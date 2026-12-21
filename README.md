# Tasker Island Integration

**English** · [Polski](README.pl.md)

Show your phone's battery level next to the camera, or put buttons on a card that run Tasker tasks when tapped. Tasker decides what to show; Essentials displays it.

[Project site and examples](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=en)

## Updating from before 1.4.1

**If you use older Tasker plugin blocks, back up your profiles and [replace the old blocks before updating](DOCS.md#updating-existing-profiles).** They won't run after the update. If you use manual **Send Intent** or **Intent Received**, see [what to change in the Action field](DOCS.md#send-and-receive). You don't need to do this for current plugin blocks.

<details>
<summary>Exact values for manual intents</summary>

| Old action | New action |
| --- | --- |
| `pl.nes0x.taskerislandintergration.SEND` | `pl.nes0x.taskerislandintegration.SEND` |
| `pl.nes0x.taskerislandintergration.TAPPED` | `pl.nes0x.taskerislandintegration.TAPPED` |

Leave **Package** as `pl.nes0x.taskerislandintergration`. For Send Intent, leave **Class** as `pl.nes0x.taskerislandintergration.SendReceiver`.

</details>

## Requirements and installation

You need Android 11 or later and Essentials with support for Island apps. The original Essentials works for basic use. You also need Tasker for the example below.

1. [Download the APK](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest) and install it.
2. In Essentials, open **Island → Island apps**, enable **Tasker Island Integration** and approve access.
3. Open Tasker Island Integration. Check that the **Island** screen says Essentials is connected.

## Tasker plugin

### Quick start: show your battery level

1. In a Tasker task, add **Plugin → Tasker Island Integration → Island action** and open its settings.
2. Choose **Pill**. Enter `battery` as the **Item ID** and `%BATT%` as the text.
3. Choose **Next: options → Next: export → Save in Tasker**, then run the task. Tasker inserts the current battery level. Run the same task again to refresh the pill.

Prefer a ready-made example? Choose **Start with a template → Phone battery**. The battery and charging templates can also save a [profile to import in Tasker](DOCS.md#sample-tasker-profiles).

## Interactive builder and configuration library

Expand the preview bar to try buttons, text input and page navigation without sending anything. **Check before adding** lets you test a real change after confirmation. For Tasker variables, it shows sample data. If you choose **Send anyway**, the island may show a variable name such as `%BATT%`. Run the task in Tasker to see the current value. [Builder guide](DOCS.md#interactive-builder)

**Tasker variables.** Tap **%** for a choice or use **⋮ → Tasker variable** for a switch. The hint shows the values Tasker accepts. For example, enter `%shape` under **Card shape**. Before the plugin action, use **Variable Set** in Tasker with **Name** `%shape` and **To** `square` or `wide`. For switches, use `true` or `false`.

For an icon or panel image, choose an image file, use a direct HTTPS link, or provide a Tasker variable containing the image as Base64. The app does not create a separate downloaded file.

Start a horizontal swipe on the preview, a card, a button or the navigation bar. Sliders and scrolling controls keep their own drags. Swipe left from the Island to open the builder. Swipe between steps or continue past Export to Settings. Swipe right to go back. The pinned preview shows other active pills when they fit.

The **Feedback** icon shows the message count and groups what needs fixing, what might not work, tips and recent results. Tap a short message at the top to open the full details.

**Nothing on the Island?** Open **Can't see the item?** in the app to check the Essentials settings. **Sent** doesn't mean Essentials displayed the item. [What the status means](DOCS.md#delivery-and-sdk-limits)

## What's new in 1.6.0

- Expand the pinned preview to try pills, lines, Brief cards and controls without sending anything. **Check before adding** tries the item on the Island.
- See warnings and test results together in **Feedback**. Swipe between steps or open only the options you need.
- Pick images from files, a direct HTTPS link, or a Tasker variable. Use **Reduce motion** in **Settings → Appearance** to turn off transitions.
- See the highlights after updating, or open **What's new** from **Settings → About**.

[Release history](CHANGELOG.md)

## Essentials compatibility

Turn on **Brief** in Essentials if you want to show cards there. If a square card looks wide, [check the Brief layout](DOCS.md#brief-cards). For features that depend on the Essentials version or the Nes0x fork, see [compatibility details](DOCS.md#island-sdk-compatibility).

To show a square card and a wide card together, give each a different ID and choose the shape in each Tasker action. Reusing an ID updates that card. Choosing a shape for the add-on in Essentials overrides both choices.

With **Custom card content** enabled, you can show a title, an image or progress on the card even when its page is off. Buttons and text input need the page.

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

## About this project

I built this while learning with Codex and GitHub Copilot. If something doesn't work, [report a problem](https://github.com/Nes0x/TaskerIslandIntegration/issues) and tell me what you tried.

[Full reference](DOCS.md) · [Build guide](docs/DEVELOPMENT_GUIDE.md#build) · [Security policy](SECURITY.md) · [GPL-3.0-only](LICENSE) · [Third-party notices](app/src/main/assets/licenses/THIRD_PARTY_NOTICES.md)
