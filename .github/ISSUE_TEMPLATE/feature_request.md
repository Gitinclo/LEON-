---
name: Feature Request
about: Propose a new digital lending, compliance, or UX capability for CrestLend
title: "[FEAT] "
labels: ["enhancement"]
---

## Problem Statement
What borrower, underwriting, compliance, or operational need does this solve?

## Proposed Solution
Describe the desired user flow and domain behavior.

## Financial & Compliance Impact
- [ ] Affects monetary calculations (must use `Long` minor units + `BigDecimal`)
- [ ] Affects loan lifecycle states (`LoanStateMachine` + `firestore.rules`)
- [ ] Requires new Firestore collection/fields (`firebase-blueprint.json` + `firestore.test.js`)
- [ ] Requires new Android permissions (must comply with Google Play least-privilege policy)
- [ ] Touches cryptographic envelopes or biometric gates

## Acceptance Criteria
- [ ]
- [ ]
