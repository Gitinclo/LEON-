---
name: Release Checklist
about: Pre-release validation gate for CrestLend Android and Firestore rules
title: "[RELEASE] vX.Y.Z"
labels: ["release"]
---

## Pre-Release Verification Gate

- [ ] `gradle :app:compileDebugKotlin` passes with exit code `0`
- [ ] `gradle :app:testDebugUnitTest` passes (`FintechCoreUnitTest`, `EnvelopeCryptoEngineTest`, `ExampleRobolectricTest`)
- [ ] `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js` passes 100%
- [ ] `gradle :app:assembleDebug` (and CI release bundle) succeeds
- [ ] Zero hardcoded secrets, zero `Float`/`Double` currency math, zero `signInAnonymously()`, zero broad storage permissions
- [ ] `firestore.rules` and `firebase-blueprint.json` are in sync and backward-compatible
- [ ] `CHANGELOG.md` and `README.md` (`Last Updated`) verified against on-disk files and `gradle/libs.versions.toml`
- [ ] UAT checklist in `docs/qa/COMPATIBILITY_AND_ACCESSIBILITY.md` completed
