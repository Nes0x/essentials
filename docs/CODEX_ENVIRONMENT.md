# Codex Cloud

Use a private Linux x86_64 workspace with Bash, Git, Python 3.11+, curl, unzip, tar and sha256sum. Review the [Android SDK terms](https://developer.android.com/studio/terms). Allow standard package hosts (Google, Gradle and Maven Central), `corretto.aws` and `api.foojay.io` plus `jitpack.io`.

From the checkout root, save `bash scripts/codex-install.sh` as the installation command. It verifies and installs Corretto 21 and Android CLI tools if missing, then calls `bash scripts/setup.sh` to install missing SDK packages, run tests and build Debug once. With tools installed, use setup alone to refresh dependencies. Publish the tested Cloud environment again after changing prerequisites.

## Reusing a workspace

Source the environment in each new Bash shell before direct Gradle calls. Setup and verification do this automatically. Cloud defaults to two workers and in-process Kotlin.

```bash
source scripts/codex-env.sh
test -x "$JAVA_HOME/bin/javac" &&
test -x "$ANDROID_HOME/platform-tools/adb" &&
test -f gradle/wrapper/gradle-wrapper.jar
```

Keep the SDK, JDK, incremental outputs, `/workspace/.gradle` and Robolectric's `~/.m2/repository`. For diagnostics only, `bash scripts/verify.sh tests` runs unit tests and `full` also builds Debug. Append `--offline --build-cache` to diagnose cache completeness. Follow [AGENTS.md](../AGENTS.md) for routine verification.
