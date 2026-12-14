# Compatibility / Kompatybilność

Essentials owns the Island SDK and maintains compatibility with the pinned and current TaskerIslandIntegration client. Check the compatibility workflow on SDK changes; record both commits and preserve existing provider contracts.

For coordinated work, clone both repositories into a separate workspace and check out the relevant branches. From TaskerIslandIntegration run:

```bash
./gradlew -PessentialsDir=../essentials :app:testDebugUnitTest :app:assembleRelease
```

This tests the explicitly selected SDK and does not change any release pin. Validate rendering and intents on a device for changes involving them.

Essentials utrzymuje SDK. Przy zmianach sprawdź kompatybilność z aktualnym i przypiętym klientem TaskerIslandIntegration, zapisz oba SHA i nie nadpisuj istniejących klonów.

Manual compatibility checks accept `tasker_ref` and use the selected workflow branch as the SDK revision. The weekly Standards drift workflow compares both main branches; for coordinated PRs, select the corresponding companion ref. These workflows never write to either repository.
