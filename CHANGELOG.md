# Changelog

**English** · [Polski](CHANGELOG.pl.md)

## 1.3.0

### Tasker
- Introduce Island action for component creation, updates and commands, and Get information for six queries.
- Extend the existing Any island event block into Island event with a selectable event filter, including background tap and delegated open. Preserve old unfiltered profiles.
- Mark dedicated creation, command, query and event blocks as legacy without removing their activities or changing saved configurations. Custom JSON and profile states stay separate.
- Add icons to Tasker blocks, component choices, event filters and query choices.

### App and builder
- Redesign the app and plugin editors with a shared forest-green palette, dark by default, plus light and system themes.
- Organize navigation into Island, Builder and Settings, with separate settings categories.
- Explain component types and localize field, choice and action labels while retaining the underlying JSON values.
- Make the step bar clickable, let Android Back return to the previous applicable step, and keep the draft during navigation.

### Compatibility and maintenance
- Extend protocol and UI regression tests, including legacy event behavior and the new filters.
- Improve CI dependency resolution and emulator checks.

[Changes since 1.2.0](https://github.com/Nes0x/TaskerIslandIntegration/compare/v1.2.0...befe3b6593b722792ee0f167a603c3596e9b2d90) · [Tasker migration guide](DOCS.md#tasker-plugin-13)

## 1.2.0
- Simplify the builder workflow and update reviewed dependencies and the Essentials SDK pin.
- Avoid unnecessary storage writes for unchanged Island entries.
- Standardize repository configuration and reuse verified CI builds when release conditions match.

## 1.1.0
- Add stable release checks, optional daily update notifications and a project icon.

## 1.0.1
- Use descriptive Kotlin names for configuration values, Tasker blocks and host payloads.
- Separate Binder sessions from command handling and organize source and tests by feature.
- Share one draft across field editors, validation and preview during composition.
- Reuse localized builder field indexes across edits and Tasker requests.
- Process expiry in one pass and persist all affected groups together.
- Reduce temporary lists when updating entries.
- Standardize CI, manual release modes and English release notes.
- Check compatibility with current Essentials in addition to the pinned SDK.

## 1.0
- Initial public release with interactive builder, shared library, Tasker integration and JSON exchange.

See https://github.com/Nes0x/TaskerIslandIntegration/releases for exact published artifacts.
