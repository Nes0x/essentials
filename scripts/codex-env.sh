# Source from Bash. Keep local developer settings outside Codex unchanged.
codex_repo_root=$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd -P)
if [[ "$codex_repo_root" == /workspace/* && -w /workspace ]]; then
    export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/workspace/.gradle}"
    export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-/workspace/android}}"
    export ANDROID_USER_HOME="${ANDROID_USER_HOME:-/workspace/.android}"
    if [[ -x /workspace/corretto21/bin/javac ]]; then
        export JAVA_HOME=/workspace/corretto21
        export PATH="$JAVA_HOME/bin:$PATH"
    fi
    # Keep Cloud builds within the memory budget.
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
        export GRADLE_OPTS="${GRADLE_OPTS:-} $proxy_args"
        if [[ -r /etc/ssl/certs/java/cacerts && "$GRADLE_OPTS" != *javax.net.ssl.trustStore=* ]]; then
            export GRADLE_OPTS="$GRADLE_OPTS -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
        fi
    fi
fi
export ANDROID_HOME="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
export ANDROID_SDK_ROOT="$ANDROID_HOME"
