## Breaking Change Summary
Clearly explain what breaks (Firestore schema, envelope version, API contract, or minimum Android API) and why.

## Mitigation & Rollout Plan
- [ ] Expand-and-contract rollout plan documented (`docs/operations/DEPLOYMENT_AND_RELEASE.md`)
- [ ] Key rotation / multi-version envelope decryption preserved (`EnvelopeCryptoEngine`)
- [ ] `CHANGELOG.md` updated with breaking change notice
- [ ] All unit, Robolectric, and Firestore rules tests updated and passing
