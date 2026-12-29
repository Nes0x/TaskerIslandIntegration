# Tasker Island Integration

**English** · [Polski](README.pl.md)

Show data from **Tasker, MacroDroid or Automate** on the Essentials Island. Display your battery level next to the camera or add a card with interactive buttons.

> [!TIP]
> **Want an even more customizable Island?** Check out [Nesland](https://github.com/Nes0x/Nesland), a standalone Android Island based on Essentials, with built-in automation integrations.

In MacroDroid, add a **Tasker/Locale Plugin** action or trigger. In Automate, use **Plug-in action** or **Plug-in event**. Select Tasker Island Integration, configure the element and save it back to the calling app. Available variables and event support depend on the host. Profile XML and the secure raw TAPPED callback remain specific to Tasker. [Plugin guide](DOCS.md#automation-hosts) · [Release notes](RELEASE_NOTES.md)

Choose from 41 languages in **Settings > App language**. Search by name or language code. Your choice also applies to the plugin editors.

In **Settings > Translations**, enable editing and hold a row, button or label in the app or plugin editor. Compare it with the English original, edit missing strings in sequence and export your local changes to JSON. Submit the file through [one pull request in Island Kit](https://github.com/Nes0x/nesland-island-kit/tree/main/translations/contributions).

## Migrating to Nesland

Already using Tasker Island Integration? Export your existing Tasker profile, task or project as XML. In Nesland, go to **Settings → Backup → Load configuration → From Tasker Island Integration**, select the export and review the converted copy before importing it back into Tasker. Supported Island actions and profiles are converted; unsupported blocks remain unchanged.

<details>
<summary>Where to find migration</summary>

<p align="center"><a href="screenshots/en-tasker-migration.png"><img src="screenshots/en-tasker-migration.png" width="420" alt="Nesland Load configuration menu with Tasker Island Integration import"></a></p>

</details>

## Get started

Requires Android 11 or later and the [original Essentials](https://github.com/sameerasw/essentials) with support for Island apps. You will need Tasker for the example below.

1. Install the APK from [GitHub Releases](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest).
2. In Essentials, open **Island → Island apps**, enable **Tasker Island Integration** and approve access.
3. In a Tasker task, add **Plugin → Tasker Island Integration → Island Action**. Choose **Pill**, set the element ID to `battery` and the text to `%BATT%`. Choose **Export → Save in Tasker**, then run the task.

Choose **Test** to review the element before sending it. Tap the pinned preview to try the controls locally. Use the bottom dock to move between steps.

You can show just a line. Leave the pill text and icon empty, then enter the line text. The dot in an empty preview stays in the editor.

After reconnecting, Essentials receives the saved items that are still active. A pending preview or expansion from the previous connection is cancelled.

When using Tasker variables for an action, element type or ID, provide a non-empty value. Display text can be cleared with an empty value.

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
    <th>Content</th>
    <th>Options</th>
    <th>Export and preview</th>
  </tr>
  <tr>
    <td align="center" valign="top"><img src="screenshots/en-basics.png" alt="Content" width="220"></td>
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

[Examples and screenshots](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=en) · [Documentation](DOCS.md) · [Essentials compatibility](DOCS.md#island-sdk-compatibility) · [Changelog](CHANGELOG.md) · [License](LICENSE)
