# Module 25: Compensation Domain Model & Validation

## 1. Compensation Component Architecture

Enterprise compensation packages consist of fixed, variable, deferred, and non-monetary components. Module 25 models these components with strict typing, arithmetic precision (`BigDecimal`), and multi-currency awareness.

```
+------------------------------------------------------------------------+
|                      Total Target Compensation (TTC)                  |
|                                                                        |
|  +--------------------+  +----------------------+  +----------------+  |
|  | Base Salary        |  | Sign-on Bonus        |  | Variable Comp  |  |
|  | (Annual / Monthly) |  | (One-time Cash)      |  | (Bonus / Comm) |  |
|  +--------------------+  +----------------------+  +----------------+  |
|                                                                        |
|  +--------------------+  +----------------------+  +----------------+  |
|  | Equity Grant       |  | Benefits Summary     |  | Special Notes  |  |
|  | (RSU / ISO / NSO)  |  | (Health / 401k / PTO)|  | (Relocation)   |  |
|  +--------------------+  +----------------------+  +----------------+  |
+------------------------------------------------------------------------+
```

### 1.1 Compensation Components Breakdown

| Field | Type | Constraint | Description |
| :--- | :--- | :--- | :--- |
| `baseSalary` | `BigDecimal` | Positive, Non-null | Fixed base cash remuneration for the position. |
| `currency` | `String` | 3-letter ISO code | Currency of remuneration (e.g. `USD`, `EUR`, `INR`, `GBP`). |
| `payPeriod` | `String` | Non-null | Frequency of base salary calculation (`ANNUAL`, `MONTHLY`, `HOURLY`). |
| `signOnBonus` | `BigDecimal` | Non-negative | One-off cash incentive upon employment commencement. |
| `variableCompensation` | `BigDecimal` | Non-negative | Performance bonus, incentive target, or sales commission. |
| `equityGrantDetails` | `String` | Max 1000 chars | Equity instrument description (units, vesting cliff and schedule). |
| `benefitsSummary` | `String` | Text | Health insurance, retirement matching, paid time off allowances. |
| `specialConditions` | `String` | Text | Non-compete clauses, background contingencies, relocation stipend. |
| `totalTargetCompensation` | `BigDecimal` | Computed | `baseSalary + (signOnBonus ?: 0) + (variableCompensation ?: 0)`. |

---

## 2. Compensation Validation Rules

The `CompensationRulesEngine` executes pre-flight validation on all draft updates, submissions, and standalone `/validate` queries.

### Validation Invariants:
1. **Positive Base Salary**: Base salary must be greater than zero.
2. **Non-negative Components**: `signOnBonus` and `variableCompensation` cannot be negative.
3. **Expiration Date Invariance**: Offer expiration date must be strictly in the future.
4. **Proposed Start Date Invariance**: If provided, proposed start date cannot be before today's date.
5. **Currency Consistency**: Offer currency is matched against the posting's currency (or flagged if different).
6. **Salary Band Compliance**:
   - `baseSalary` is checked against `jobPosting.salaryMin` and `jobPosting.salaryMax`.
   - If `baseSalary < salaryMin`, an under-minimum exception is required.
   - If `baseSalary > salaryMax`, an over-maximum exception is required.

