---
name: tasker-cloud
description: Start a Codex Cloud session for TaskerIslandIntegration and verify Android changes using the prepared Essentials checkout and Gradle cache.
---

From the repository root, follow AGENTS.md. In each new Bash shell run
`source scripts/codex-env.sh` before direct wrapper calls. Verification scripts
source it automatically. Keep at most two workers and Kotlin in-process.

On startup check the prepared environment cheaply:

```bash
source scripts/codex-env.sh
test -x "$JAVA_HOME/bin/javac" &&
test -x "$ANDROID_HOME/platform-tools/adb" &&
test -f gradle/wrapper/gradle-wrapper.jar &&
test -d "$ESSENTIALS_DIR/island-sdk-compose" &&
test "$(git -C "$ESSENTIALS_DIR" rev-parse HEAD)" = "$sdk_pin"
```

Reuse the existing workspace. Run `bash scripts/codex-install.sh` only for
missing tools, a missing pin or changed build requirements. It includes setup
and full verification. Preserve modified SDK checkouts and use a separate
ESSENTIALS_DIR if necessary.

Follow AGENTS.md for verification scope. Run the lightweight static checks locally.
Use targeted tests or module compilation when helpful; use `bash scripts/verify.sh tests --build-cache` or `bash scripts/verify.sh full --build-cache` only when full local diagnostics are needed. GitHub Actions is the default final verification for the exact PR head; inspect existing runs and do not duplicate them. Offline verification is for environment/cache diagnostics only, not routine work.
Keep incremental outputs. Avoid clean, forced reruns and dependency refreshes.
Report device and CI coverage separately. Do not publish the app.
