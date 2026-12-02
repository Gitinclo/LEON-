# Amortization Math, Effective APR & Fee Disclosures

- **Last Updated:** `02/12/2026`
- **Source of Truth:** `app/src/main/java/com/example/domain/FinancialMathEngine.kt`
- **Verification Tests:** `app/src/test/java/com/example/FintechCoreUnitTest.kt`

---

## 1. Integer Minor-Unit & Fixed-Point Arithmetic Mandate

- Every monetary value is stored as `Long` integer minor units (`100 paise = ₹1.00`, `100 cents = $1.00`).
- Interest rates and APRs are stored as `Int` basis points (`100 bps = 1.00%`).
- All calculations execute using `java.math.BigDecimal` with `MathContext.DECIMAL128` and banker's rounding (`RoundingMode.HALF_EVEN`). IEEE-754 `Float` / `Double` arithmetic is strictly prohibited.

## 2. Reducing-Balance EMI Formula

For approved principal $P$ (minor units), monthly rate $r = \frac{\text{annualRateBps}}{10000 \times 12}$, and tenure $n$ months:

$$\text{EMI} = P \times \frac{r (1 + r)^n}{(1 + r)^n - 1}$$

- For `annualRateBps == 0`, $\text{EMI} = \text{round}(P / n)$.
- Each installment $k \in \{1 \dots n\}$ computes:
  - `interestComponentMinor = round(openingBalance * r)`
  - `principalComponentMinor = emiMinor - interestComponentMinor`
- **Final Installment Penny-Exact Reconciliation:** Installment $n$ sets `principalComponentMinor = remainingPrincipalMinor` so that:
  $$\sum_{k=1}^{n} \text{principalComponentMinor}_k \equiv P \quad (\text{exact to 0 minor units})$$

## 3. Effective Annual Percentage Rate (APR) & Processing Fees

- Upfront `processingFeeMinor` is deducted or disclosed transparently in the **Key Fact Statement (KFS)**.
- Net cash disbursed to the borrower is `netDisbursed = P - processingFeeMinor`.
- Effective APR (`aprBps`) is solved via iterative Newton-Raphson / bisection root-finding over the exact installment cash-flow series so that the present value of all scheduled payments equals `netDisbursed`.

## 4. Cooling-Off Exit Fee Policy

During the statutory `coolingOffHours` look-up window after `DISBURSED`, a borrower may exit penalty-free by returning principal plus proportionate APR. The reversal is posted atomically as a `COOLING_OFF_REVERSAL` double-entry ledger group.
