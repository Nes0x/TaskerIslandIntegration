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
- Before a release, review the actual first-parent code diff from the most recent published release and update the current version entry in `CHANGELOG.md`. Write concise, professional English for users; use only non-empty `New Features`, `Improvements`, `Bug Fixes`, `Performance` and `Breaking Changes` sections. Consolidate related changes, omit internal maintenance and commit-level details, and never describe existing behavior as new. Explain compatibility changes and migration steps clearly; do not repeat changes already documented in an earlier beta. If stable promotes the exact beta commit, the release workflow omits the already published change summary.
- Release notes must be prepared and structurally validated by `scripts/release_notes.py` before signing or publication. Never use raw commit messages or GitHub-generated commit lists as release notes. The workflow's `build` mode validates and previews notes without publishing.
