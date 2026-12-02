---
name: Performance Regression
about: Report UI jank, slow EMI calculation, document hashing latency, or APK size growth
title: "[PERF] "
labels: ["performance"]
---

## Regression Summary
Describe the observed latency, frame drop, or APK size regression.

## Target Area
- [ ] Jetpack Compose recomposition / frame timing
- [ ] `FinancialMathEngine` amortization computation
- [ ] `KycDocumentInspector` SHA-256 streaming hash (`Dispatchers.IO`)
- [ ] `EnvelopeCryptoEngine` / `AndroidKeystoreKeyProvider`
- [ ] Cold start time / APK dependency bloat

## Benchmark Evidence
- Baseline metric:
- Regressed metric:
- Device / API level:
