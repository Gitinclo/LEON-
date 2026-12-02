## Hotfix Summary
- **Related Incident / Advisory:**
- **Severity:** SEV-1 / SEV-2
- **Root Cause:**

## Hotfix Verification
- [ ] Minimal, strictly scoped patch (no unrelated refactors)
- [ ] Regression test added (`FintechCoreUnitTest` / `EnvelopeCryptoEngineTest` / `firestore.test.js`)
- [ ] Double-entry ledger balance invariant preserved
- [ ] `gradle :app:testDebugUnitTest` and `gradle :app:assembleDebug` verified
