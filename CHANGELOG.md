# Changelog

## 1.7.1

- Export edited strings to one contribution file and submit them through the shared Island Kit translation inbox.
- Translate missing app and plugin labels, editor controls and messages across the 41 supported languages. Shorten setup and update instructions.

## 1.7.0 (2026-12-28)

- Hold any part of the confirmation, appearance, preview, profile and library controls to translate them without running their actions.
- Translate update controls across their full touch area. Keep status text in the current language and bound release metadata reads.
- Save plugin actions, conditions and events from MacroDroid and Automate as well as Tasker. Keep the original Essentials connection, saved profiles and secure Tasker callback.
- Match the editor save label to the calling app and make the full save button available to the translation editor.

- Keep Test in the Creator's bottom dock across all steps, expanded previews and commands; remove the duplicate review action above.

- Use the shared full-area translation targets and context-menu focus in the Creator dock.

- Edit labels by holding a row or control in the app and plug-in editors. Review missing translations, validate formatting and export local changes as XML.
- Remove event and Send Intent instruction panels from the Builder export step. JSON copy, Send Intent, profiles and event delivery remain available.

- Search and select the app language in Settings. Keep the builder and plugin editors in sync and preserve parent scroll positions when navigating options.

- Added the 41 shared language choices and reused compatible Island Kit translations; missing text uses English.

- Replace remaining up/down ordering buttons in Creator with the shared drag reorder editor, preserving nested items, action order, Save and Cancel.

- Restore expiry checks at startup and after clock changes. Drain overdue cards before replacing the same ID and ignore duplicate switch state callbacks.
- Reject ambiguous documents, invalid SEND extras and empty dynamic targets. Omit retired extensions from raw JSON and library exports while retaining existing drafts.
- Share typed Tasker XML records with the importer and keep the original Essentials package, editor names, action codes and SDK limits.

- Hide empty compact content without sending a placeholder dot to Essentials. Preserve lines, expanded views and user-entered dots.
- Use shared Tasker fields, confirmation dialogs and localized validation. Keep original Essentials capabilities and existing Tasker profiles.

- Match the Nesland Builder with the shared layout, pinned preview, feedback and floating dock. Improve short-window navigation, initial keyboard focus and status icons while keeping the Essentials host adapter unchanged.

- Share editor labels and validation messages with Island Kit. Localize exported task names and align English and Polish plugin labels.

- Ignore callbacks from a replaced host connection, including option updates and late disconnects.
- Share command, event and expiry rules with Island Kit. Retain the original SDK delivery and Brief interaction policies.

## 1.7.0

### Changes
- Focus on the original Essentials provider SDK and remove non-standard timer and swipe callbacks from new configurations.
- Remove host-variant choices and unsupported plugin filters; keep the existing Tasker package, supported actions, queries and events.
- Preserve readable saved configurations and omit retired fields from exports and host publications. Previously granted SDK access keeps the same certificate verification.

## 1.6.0

### New Features
- See a short What's new summary after updating. Reopen it from Settings → About.
- Add an image from local files, a direct HTTPS link, or a Tasker variable. Linked images do not create a file in Downloads.

### Improvements
- Expand the pinned preview and try Brief cards, switches, buttons, page navigation and audio panel controls without sending anything.
- Swipe between steps and open only the settings for the section you're editing. Use Reduce motion in Appearance to disable app transitions.
- Find warnings, display limitations and test results together in Feedback.

### Bug Fixes
- Keep the default pill from appearing twice after a test and prevent normal scrolling from accidentally closing the preview.
- Preserve legacy Brief tap actions in Tasker profiles, respect pill priority in previews, and omit private expiry timestamps from exports.

## 1.5.1

### Improvements
- See the preview, warnings and test option from every step in the app and Tasker editors.
- Find separate settings for the pill, line, expanded view and shared colors. See when Essentials settings affect the result.
- See the values Tasker variables accept, with examples in English and Polish.
- Use one picker for Material icons, emoji and custom images in supported fields.

### Bug Fixes
- Skip oversized images received by the add-on when possible and report what was left out.
- Keep the selected item type when a Tasker variable supplies a clear command.
- Round the expanded preview and use the Island layout settings reported by Essentials.
- Preserve custom Brief card content when its page is off, and improve text contrast on custom backgrounds.

## 1.5.0

### New Features
- Export matching battery and charging profiles that use the native Tasker plugin.
- Choose system colors, a preset palette or a custom color for the app. Select custom colors or Tasker variables in supported fields.

### Improvements
- Updated for Essentials 23.0, including wide and square layouts in Brief.
- Search the bundled Material Rounded catalog in every icon slot, including expanded headers.
- Review variable-based layouts with sample data or send a test with display variables left as written.
- Find your way around the app and Tasker editor more easily with grouped settings, clearer sections, categorized templates and simpler feedback.

### Bug Fixes
- Keep the builder footer next to the keyboard when editing text.
- Apply the requested Brief card shape when Essentials supports it.

## 1.4.1

### Breaking Changes
- Corrected the SEND and TAPPED action names. The published package and component names did not change.
- Removed the legacy Tasker blocks.

## 1.4.0

- Simplify setup and improve English and Polish wording.
- Show relevant options and character-limit warnings only when needed.
- Review tests and deletions before confirmation.
- Provide delivery feedback and troubleshooting for missing items.

## 1.3.0

### New Features
- Create and update Island components, issue commands, and query six types of information through the new Island action and Get information Tasker blocks.
- Choose a specific Island event or listen to all events, with optional event filters.

### Improvements
- Use the shared green theme and reorganized navigation in the app and Tasker editors, with dark, light and system appearance options.
- Navigate builder steps directly or with Android Back while keeping the current draft.
- See clearer component descriptions and localized field, choice and action labels without changing the saved JSON values.
- Keep existing Tasker profiles working: older blocks remain available, and existing unfiltered event configurations retain their behavior.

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

[Changes since 1.2.0](https://github.com/Nes0x/TaskerIslandIntegration/compare/v1.2.0...befe3b6593b722792ee0f167a603c3596e9b2d90)
