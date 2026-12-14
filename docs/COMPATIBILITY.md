# Compatibility / Kompatybilność

Normal builds use the reviewed revision in config/essentials-sdk.toml. The README checkout examples must match it. Do not copy the entire Essentials version catalog or wrapper over the companion; run `python3 scripts/sync_essentials.py` against the pinned SDK and review changes individually.

For coordinated SDK work, clone both repositories into a separate workspace, check out the intended branches, and run from TaskerIslandIntegration:

```bash
./gradlew -PessentialsDir=../essentials :app:testDebugUnitTest :app:assembleRelease
```

Record both commit SHAs and test on a device for changes involving intents, plugin contracts and rendering. This explicit development override is not a release verification.

Normalne kompilacje używają rewizji z config/essentials-sdk.toml. Zmiany w obu projektach testuj w osobnym środowisku powyższym poleceniem; zapisz oba SHA. Nie zmieniaj istniejącego klonu ani przypiętej rewizji bez przeglądu.

Manual Compatibility Tests accept `essentials_ref` and use the selected workflow branch as the companion revision. Essentials hosts the weekly Standards drift check across both main branches; both tests record exact commit IDs.
