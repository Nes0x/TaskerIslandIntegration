# Tasker Island Integration

**English** · [Polski](README.pl.md)

Show Tasker data on the Essentials Island. Display your battery level next to the camera or add a card with buttons that run Tasker tasks.

## Get started

Requires Android 11 or later and Essentials with support for Island apps. You will need Tasker for the example below.

1. Install the APK from [GitHub Releases](https://github.com/Nes0x/TaskerIslandIntegration/releases/latest).
2. In Essentials, open **Island → Island apps**, enable **Tasker Island Integration** and approve access.
3. In a Tasker task, add **Plugin → Tasker Island Integration → Island action**. Choose **Pill**, set the item ID to `battery` and the text to `%BATT%`. Choose **Next: options → Next: export → Save in Tasker**, then run the task.

**Updating from before 1.4.1?** Back up your profiles and [replace old plugin blocks before updating](DOCS.md#updating-existing-profiles). For manual intents, [check the action names](DOCS.md#send-and-receive).

<details>
<summary>Manual intent names</summary>

- `pl.nes0x.taskerislandintergration.SEND` → `pl.nes0x.taskerislandintegration.SEND`
- `pl.nes0x.taskerislandintergration.TAPPED` → `pl.nes0x.taskerislandintegration.TAPPED`

Keep the package: `pl.nes0x.taskerislandintergration`. Send Intent class: `pl.nes0x.taskerislandintergration.SendReceiver`.

</details>

## Island in action

<img src="screenshots/island-compact.png" alt="Live stream pill" width="360"> <img src="screenshots/Screenshot_20261213-002326.Tasker%20Island%20Integration~2.jpg" alt="Expanded Island view" width="360">

[Examples and screenshots](https://nes0x.github.io/EssentialsProjects/tasker.html?lang=en) · [Documentation](DOCS.md) · [Essentials compatibility](DOCS.md#island-sdk-compatibility) · [Changelog](CHANGELOG.md) · [License](LICENSE)
