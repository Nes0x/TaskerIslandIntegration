# TaskerIslandIntegration

Check `git status -sb`, remotes and recent history against current `origin/main`. Preserve local edits. Target `main` on a focused branch. Use English for technical docs, Conventional Commits and release notes.

Read the relevant [test map](docs/DEVELOPMENT_GUIDE.md#code-and-tests), tests and [Tasker contract](DOCS.md) before editing.

- Preserve the application ID, manifest components, public actions, extras, saved profiles and JSON. Keep UI strings and both root READMEs aligned in English and Polish. Keep other documentation in English. Keep private profiles and tokens out of Git.
- Keep host changes separate. Use the [reviewed SDK pin](config/essentials-sdk.toml) and follow the [SDK update procedure](docs/DEVELOPMENT_GUIDE.md#sdk-updates).

## Verification

- Run `bash scripts/verify.sh static` (includes staged and unstaged diff checks). Review new files and links. Documentation alone needs no Gradle.
- In Codex, source `scripts/codex-env.sh` before direct wrapper calls. Reuse caches and [provision only when needed](docs/CODEX_ENVIRONMENT.md). Use focused tests or module compilation for risky changes and diagnostics.
- Check existing PR runs for the exact head SHA. Require relevant CI before merging. Fix failures and cover missing checks locally or in build-only CI without duplicating builds. Report local, CI and device results separately.
- Follow the [release gates](docs/RELEASING.md). Preserve keys, tags and history. Never publish without explicit owner approval.
