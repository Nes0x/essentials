# Pre-release checklist

- [ ] Review exact source commit and compatible SDK revision.
- [ ] Static checks, unit tests, release build and emulator smoke test pass.
- [ ] Relevant cross-project compatibility checks pass.
- [ ] Verify FORK_BUILD increases, versionCode does not decrease and package ID and certificate match the prior APK. Keep versionCode unchanged for another fork build of the same upstream version.
- [ ] Review bilingual docs, release notes, licenses and dependency changes.
- [ ] Verify source archive and SHA256SUMS.txt against signed APK.
- [ ] Obtain explicit owner approval for publication; never replace an existing release.
