# Codex Cloud

Use a private Linux x86_64 workspace with Bash, Git, Python 3.11+, curl, unzip, tar and sha256sum. Review the [Android SDK terms](https://developer.android.com/studio/terms). Allow standard package hosts (Google, Gradle and Maven Central), `corretto.aws` and `github.com` for the sibling Island Kit checkout.

From the checkout root, save `bash scripts/codex-install.sh` as the installation command. It verifies and installs Corretto 21 and Android CLI tools if missing, then calls `bash scripts/setup.sh` to install missing SDK packages and verify the sibling kit. Setup does not build or run tests. Publish the tested Cloud environment again after changing prerequisites.

## Reusing a workspace

Source the environment in each new Bash shell before direct Gradle calls. Setup and verification do this automatically. Cloud defaults to two workers and in-process Kotlin.

```bash
source scripts/codex-env.sh
test -x "$JAVA_HOME/bin/javac" &&
test -x "$ANDROID_HOME/platform-tools/adb" &&
test -f gradle/wrapper/gradle-wrapper.jar &&
test -d "$ISLAND_KIT_DIR/island-sdk-compose" &&
test -d "$ISLAND_KIT_DIR/island-cards-core"
```

Cloud uses `/workspace/nesland-island-kit`. To select an existing checkout, set `ISLAND_KIT_DIR` before sourcing. Setup never clones or modifies the kit. Use `bash scripts/verify.sh --check-kit` to validate it. Run `bash scripts/verify.sh full` only after a whole phase is complete; it runs the full unit-test suite and Debug Build without a clean build. See [Island Kit setup](DEVELOPMENT_GUIDE.md#build).

Keep the Island Kit checkout, JDK, incremental outputs, `/workspace/.gradle` and Robolectric's `~/.m2/repository`. Do not run builds or tests between subtasks. Use Gradle Daemon, build cache and incremental compilation; avoid clean builds. Release Build is only for a release. Follow [AGENTS.md](../AGENTS.md) for mandatory phase-end verification.
