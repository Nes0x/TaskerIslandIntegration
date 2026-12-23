# Tasker Island Integration 1.6.0 refactoring audit

Historical baseline: `origin/main` at `5ee2e52` before the local Island Kit migration. The review covered Android entry points, Tasker bundles and events, editor state, JSON interchange, local storage, validation, rendering, publication, expiry and delayed host calls. Current Island Kit pinning is documented in [config/island-kit.toml](../config/island-kit.toml).

## Findings and regression coverage

| Finding | Change | Local check |
|---|---|---|
| Feature directories shared one Kotlin package. Validation lived alongside Compose editors. | Packages now follow the [test map](DEVELOPMENT_GUIDE.md#code-and-tests). Configuration and display models have no dependencies on editor screens or live sessions. | Compile the app and tests, then check manifest routes with `scripts/verify.sh static`. |
| The JSON dialog parsed a document twice and created a temporary editor. | Prepare and validate one private draft off the UI thread, then apply it on the main thread. Keep whole-list variables and explicit clears in raw fields. | BuilderIntegrationTest, BuilderRulesTest |
| The raw document exporter removed only the top-level token. The batch encoder retained private deadlines. | Strip credentials and absolute deadlines at configuration boundaries, preserving opaque data and private storage. | ConfigurationJsonTest, BuilderIntegrationTest |
| Editing a nested array could change it to a string. An explicit empty string could be treated as an absent property. | Route nested changes through ConfigurationJson.update and preserve incomplete input for correction. | ConfigurationJsonTest |
| The plugin could discard a legacy Brief tap before resolving the alias. | Resolve the alias before field selection. An explicit brief_tap takes precedence. | PluginProtocolTest |
| The preview preferred larger priority numbers and ignored overrides. | Keep the draft first. Rank live, visible siblings by the lower effective priority, including priority_override. Essentials can apply private user ordering. | PreviewStripTest, BuilderVisualAccuracyTest |
| A gesture could schedule a line preview for a replaced entry. | Require the original live entry and current Binder connection for delayed peek. Respect hidden lines. | BriefInteractionTest |
| Recomposition rebuilt validation and feedback for unchanged values. Image checks walked lists too small to hold oversized content. | Derive rules per draft, reuse parsed cells and pages, defer formatted JSON until needed and skip unnecessary image scans. Separate interruptible reads from image encoding. | BuilderIntegrationTest, BuilderImageSourcesTest, BuilderUiTest, PluginProtocolTest |

## Compatibility and remaining verification

The application ID, manifest components, eight Tasker blocks, event and output names, stored preference keys, positional recovery arrays, authentication and SDK revision remain unchanged. The refactor requires no profile migration. The existing field policies, Pill builder and host payload factory cover the variable behavior. The app directly uses its SDK, Tasker, AndroidX, Compose, coroutine and Gson dependencies. Gson performs strict document parsing while Android JSON handles editable lists and legacy string extras.

Robolectric uses a test Binder host. Follow the [device matrix](DEVELOPMENT_GUIDE.md#device-test-matrix) for an in-place upgrade, approval and revocation, actual Tasker substitution and callbacks, display on both host variants and accessibility. Measure frame timing and peak memory on a device with image-heavy drafts before making quantitative performance claims.
