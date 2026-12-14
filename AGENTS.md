# TaskerIslandIntegration

[English](#english) · [Polski](#polski)

[Polski](AGENTS.pl.md)

Read the [developer guide](docs/DEVELOPMENT_GUIDE.md) and [Tasker contract](DOCS.md).

### Start of session

1. Check `git status -sb`, `git remote -v` and `git log -3 --oneline`. Preserve local changes.
2. Compare the working branch with current `origin/main`. Essentials supplies the SDK. Keep host changes separate.
3. Find the affected area in the test map and read the related tests before editing.

### Verification

- Preserve the application ID, public actions, extras and saved configurations. Update both language versions of the documentation and UI together.
- Always run `python3 scripts/check_project.py` and `git diff --check` (including staged changes); review new files. The validator covers bilingual resources and project contracts. Documentation-only changes do not require Gradle.
- For code changes, use focused tests or compile the affected module locally when useful for debugging, especially for risky logic, SDK/ABI changes or regressions. Use the existing environment and cache; do not routinely run the complete test suite or assemble APKs locally just to repeat CI.
- GitHub Actions is the default final verification: submit changes to a PR and check the existing workflows for the exact head SHA. Require successful relevant CI checks before merging; fix failures, and use build-only CI or equivalent local checks when a required check is not covered. Do not start duplicate runs. Do not claim unrun checks passed.
- Full local builds/tests, offline benchmarks, provisioning and device/emulator tests are on demand (e.g. diagnosing failures, environment changes or explicit requests). Never skip compatibility or release gates; report local, CI and device results separately.
- Code PRs to main run Android CI without publishing; main pushes do not start a build. Verify direct main changes with manual build-only mode if not publishing. Manual dispatch on main defaults to build only; publication requires explicit owner approval and emulator verification. Use English Conventional Commits and release notes; preserve published tags, commit history and signing keys. See docs/RELEASING.md. Check existing runs for the SHA before dispatch. Keep keys, passwords and private Tasker profiles out of Git.

- For a new or outdated Codex environment, follow [environment setup](docs/CODEX_ENVIRONMENT.md). Use `bash scripts/verify.sh` with the appropriate mode, keeping all mandatory checks. Reuse prepared dependencies; do not clean Gradle caches without a reason.


- Follow [ecosystem standards](docs/ECOSYSTEM_STANDARDS.md). Use config/essentials-sdk.toml as the canonical pin; README examples must match.
