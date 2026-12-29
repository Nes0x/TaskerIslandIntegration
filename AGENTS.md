# TaskerIslandIntegration

## Before editing

- Check `git status -sb`, remotes and recent history against `origin/main`. Use a focused branch targeting `main` and preserve local edits.
- Read the relevant [test map](docs/DEVELOPMENT_GUIDE.md#code-and-tests) and [Tasker contract](DOCS.md).
- Target only the original Essentials provider SDK. Do not expose host-specific extensions or add special fork detection. Retain the SDK signature/grant flow and read previously saved profiles; omit retired fields from exports and publications.
- Keep the package ID, Tasker blocks, saved profiles and JSON compatible. Keep host changes separate and follow the [Island Kit update guide](docs/DEVELOPMENT_GUIDE.md#island-kit-updates). Never commit private profiles or tokens.

## Architecture

- Match Kotlin packages to feature directories under `pl.nes0x.taskerislandintegration`. Only the published entry points in `Components.kt` use the historical spelling. Mirror packages in tests and maintain the [test map](docs/DEVELOPMENT_GUIDE.md#code-and-tests).
- Keep field aliases, limits, flags and list formats in `configuration`. Share `SurfaceRow` and `SurfaceButton` between editors and surfaces. Keep `configuration.validation` and `island.model` independent of screens, storage, live sessions and plugin receivers.
- Keep Android components and Tasker wire names stable. Treat `IslandConfiguration` as wire or draft data. A missing field, an explicit empty value and an unresolved Tasker variable have different meanings. Resolve merges and host capabilities before constructing immutable display models.
- Group related values in domain types such as `Pill`, `PillLine` and `BriefCard`. Use a builder for dependent defaults and optional parts. Prefer a constructor for simple values. Map models to SDK types only in the host adapter. Use that same adapter for previews.
- Let `BuilderRules` select the field policy. Use focused validators for scalar constraints, nested lists and batches. Check draft literals immediately and revalidate resolved input before side effects. Keep validation independent of Compose, Binder and persistence.
- Use `ConfigurationJson` for configuration parsing, list encoding, storage and export. Preserve scalar types and legacy string lists where applicable. Keep tokens out of exports and expiry metadata in private storage. Use structured JSON APIs for unrelated envelopes such as update metadata.
- Parse imported documents into a private `DraftImport`. Validate before applying a confirmed import. Preserve the active editor's credentials. Never remove similarly named keys from opaque user data. Keep reusable field substitution in the Kit's `island-tasker-plugin`; keep query outputs in app `tasker` and capability filtering and SDK mapping in `host`.
- Keep command execution, expiry transitions and Binder lifetime separate. Scope delayed operations to the active connection and original entry identity. Prefer a small state object or a strategy when behavior varies. Keep simple exhaustive decisions local and introduce an interface only for real alternatives.
- Cover each new field across import, validation, preview, publication and round trips. Test old profiles, unavailable capabilities, cancellation and signature-dependent behavior. Follow the [test map](docs/DEVELOPMENT_GUIDE.md#code-and-tests).

## Architecture boundaries after Phases 2B and 2C

- Keep reusable visual components in the Kit's `island-cards-ui` design package; it must not depend on feature or application packages.
- Keep `Delivery`, `Dispatch` and Binder session ownership in `host`. `host` and `island` must not depend on `tasker` or UI packages.
- Keep the `IslandEvents` seam and pending-event correlation in `events`; install the Tasker adapter from the app entry point.
- Keep shared builder state, forms, templates and feedback in the sibling Kit's `island-cards-ui`; app-level orchestration, storage and host tests stay in `builder`. Tasker-specific profile/export screens are injected through composable callbacks.
- Keep Android application entry points in `app`; preserve the fully qualified Tasker and host component wrappers in `Components.kt` exactly.

## UI and documentation

- Keep `BuilderLayout`, `BuilderPreviewSurface`, `BuilderDock`, step navigation, responsive sizing and keyboard focus behavior in `island-cards-ui` for both consumers. Use the shared information and warning glyphs and verify narrow/short layouts in light and dark themes.
- Keep reusable editor state and widgets in `island-cards-ui`; keep Essentials-dependent preview and delivery in the app behind `IslandPreviewRenderer`. Explanations stay in the shared feedback UI and preview actions stay local until the user confirms a test.
- Derive rules per draft. Invalidate localized feedback on language, capability or result changes. Keep image reads and document parsing cancellable and scoped to their editor. Apply results on the main thread and avoid retaining image data in global caches.
- Follow [UI defaults](docs/DEVELOPMENT_GUIDE.md#ui-defaults). Reuse the theme and components, group related settings, and use one meaningful Material-style icon without repeating it nearby.
- Keep the app and Tasker editors consistent.
- Keep UI strings and both READMEs aligned in English and Polish. Write technical docs and commit messages in English; use Conventional Commits.

## Verification

- Do not run builds, tests, or an emulator after individual changes or subtasks. Run the complete applicable test suites and Debug Build only after the whole phase is complete.
- If final verification fails, fix the issue and rerun only the necessary checks. Use Gradle Daemon, build cache and incremental compilation; avoid clean builds. Run Release Build only before an application release. Deviations require explicit owner approval.
- Check CI for the exact PR head before merging. Distinguish local checks, CI, and device results.

## Pull request handoff

- Leave unfinished work in draft. Mark it ready only when finished and permitted. If asked not to merge, leave the PR in draft or use `no-auto-merge`. Follow [manual review rules](docs/RELEASING.md#pr-readiness-and-build). Do not bypass Copilot workflow approvals.

## Release notes

- Keep release-specific highlights out of both READMEs. Link to the changelog instead; put release notes in GitHub Releases and in-app highlights in the app.

- Add `## Release notes` to the PR using the [English format](docs/RELEASING.md#release-notes). Describe verified user-visible changes, or use `None` for internal work.
- Follow the [release checklist](docs/RELEASING.md#release-checklist) for preview and publication. Check both the beta and stable ranges in the read-only preview. Preserve signing keys, tags and history. Never publish without explicit owner approval.

## Island Kit

- SDK, SDK Compose, card core, card UI and Tasker plugin come from the sibling repository `../nesland-island-kit` via `includeBuild`, as `pl.nes0x.islandkit:*:1.0.0`. The app retains the Essentials host adapter, stable component wrappers and host-aware plugin dispatch; the Kit provides reusable editor and Tasker contracts. This repository no longer builds against `../essentials`.
- Run the Kit's complete unit-test and Debug Build tasks alongside the app checks at the end of the phase. The new modules have standalone CI in the Kit repository and are also checked by the app workflow.
- The Island Kit repository is staged privately at Nes0x/nesland-island-kit. The staging CI checks the pinned revision using a read-only deploy key stored in GitHub Secrets. No artifacts have been published. Do not change visibility or publish independently.
- Do not re-add local copies of those packages. Change shared code in the kit and keep the wire contract (`com.sameerasw.island.*`, AIDL), `applicationId`, and Tasker component names unchanged.


## Owner-controlled CI and release

CI only validates PRs; no automatic merge, APK assembly on PRs, or Build dispatch on main. Only the owner may request a manual Build, signed-test or published release. Keep signing isolated in android-release on main. Never change the existing production certificate.
