# Source from Bash. Keep local developer settings outside Codex unchanged.
codex_repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)
if [[ "$codex_repo_root" == /workspace/* && -w /workspace ]]; then
    # Keep a dedicated, revision-specific checkout; do not reset another repository.
    sdk_pin=$(sed -nE 's/^git -C \.\.\/essentials checkout --detach ([0-9a-f]{40})[[:space:]]*$/\1/p' "$codex_repo_root/README.md")
    [[ "$sdk_pin" =~ ^[0-9a-f]{40}$ ]] || { echo "Invalid SDK pin in README.md" >&2; return 1; }
    export ESSENTIALS_DIR="${ESSENTIALS_DIR:-/workspace/tasker-essentials-$sdk_pin}"
    export ORG_GRADLE_PROJECT_essentialsDir="$ESSENTIALS_DIR"
    export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/workspace/.gradle}"
    export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/workspace/android}}"
    export ANDROID_USER_HOME="${ANDROID_USER_HOME:-/workspace/.android}"
    if [[ -x /workspace/corretto21/bin/javac ]]; then
        export JAVA_HOME=/workspace/corretto21
        export PATH="$JAVA_HOME/bin:$PATH"
    fi
    # Apply Cloud defaults to direct wrapper calls and every verification mode.
    if [[ "${GRADLE_OPTS:-}" != *-Dorg.gradle.workers.max=* ]]; then
        export GRADLE_OPTS="${GRADLE_OPTS:-} -Dorg.gradle.workers.max=2"
    fi
    if [[ "$GRADLE_OPTS" != *-Dorg.gradle.project.kotlin.compiler.execution.strategy=* ]]; then
        export GRADLE_OPTS="$GRADLE_OPTS -Dorg.gradle.project.kotlin.compiler.execution.strategy=in-process"
    fi
    # Java does not automatically use HTTPS_PROXY or the system CA store.
    if [[ -n "${HTTPS_PROXY:-}" && "${GRADLE_OPTS:-}" != *https.proxyHost=* ]]; then
        proxy_args=$(python3 - <<'PY'
import os
from urllib.parse import urlsplit
proxy = urlsplit(os.environ["HTTPS_PROXY"])
if proxy.hostname and proxy.scheme == "http":
    print(f"-Dhttps.proxyHost={proxy.hostname} -Dhttps.proxyPort={proxy.port or 80}")
PY
)
        export CODEX_TEST_JAVA_OPTS="$proxy_args"
        export GRADLE_OPTS="${GRADLE_OPTS:-} $proxy_args"
        if [[ -r /etc/ssl/certs/java/cacerts && "$GRADLE_OPTS" != *javax.net.ssl.trustStore=* ]]; then
            export CODEX_TEST_JAVA_OPTS="$CODEX_TEST_JAVA_OPTS -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
            export GRADLE_OPTS="$GRADLE_OPTS -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
        fi
    fi
fi
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
