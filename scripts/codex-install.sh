#!/usr/bin/env bash
# Bootstrap a Linux x86_64 Codex machine without root privileges.
set -euo pipefail
cd "$(dirname "${BASH_SOURCE[0]}")/.."
source scripts/codex-env.sh
tmp=$(mktemp -d /workspace/codex-install.XXXXXXXX)
trap 'rm -rf -- "$tmp"' EXIT
fetch() { curl --fail --silent --show-error --location --retry 3 --proto '=https' "$1" -o "$2"; }

if [[ ! -x "$ANDROID_HOME/cmdline-tools/latest/bin/sdkmanager" ]]; then
    fetch https://dl.google.com/android/repository/commandlinetools-linux-17093898_latest.zip "$tmp/tools.zip"
    echo "c71a5ad028f8cd0ed744b0876beb0007f93d082a7ba3e215685bb2b6420da9d3  $tmp/tools.zip" | sha256sum -c -
    unzip -q "$tmp/tools.zip" -d "$tmp"
    mkdir -p "$ANDROID_HOME/cmdline-tools"
    mv -T "$tmp/cmdline-tools" "$ANDROID_HOME/cmdline-tools/latest"
fi

if [[ ! -x /workspace/corretto21/bin/javac ]]; then
    archive=amazon-corretto-21-x64-linux-jdk.tar.gz
    fetch "https://corretto.aws/downloads/latest_sha256/$archive" "$tmp/sha256"
    fetch "https://corretto.aws/downloads/latest/$archive" "$tmp/jdk.tar.gz"
    digest=$(awk 'NR==1 {print $1}' "$tmp/sha256")
    [[ "$digest" =~ ^[[:xdigit:]]{64}$ ]]
    echo "$digest  $tmp/jdk.tar.gz" | sha256sum -c -
    mkdir "$tmp/jdk"
    tar -xzf "$tmp/jdk.tar.gz" --strip-components=1 -C "$tmp/jdk"
    mv -T "$tmp/jdk" /workspace/corretto21
fi
# Keep Gradle and Kotlin within one heap on 8 GiB Cloud workers.
gradle_args=(--max-workers=2 -Pkotlin.compiler.execution.strategy=in-process)
bash scripts/setup.sh "${gradle_args[@]}"
bash scripts/verify.sh full --offline "${gradle_args[@]}"
