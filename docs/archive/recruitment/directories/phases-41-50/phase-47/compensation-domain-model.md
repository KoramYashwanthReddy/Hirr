# Compensation Domain Model & Calculation Rules

## 1. Domain Entities & Provenance

HirrApp enforces strict provenance tracking across all compensation terms:

| Category | Source Entity | Provenance Tag | Guarantees / Nature |
| :--- | :--- | :--- | :--- |
| **Advertised Salary** | `JobPosting` | `EMPLOYER_PROVIDED` | Public hiring guidance. Not an offer. Not guaranteed. |
| **Personal Offer** | `JobOffer` | `EMPLOYER_PROVIDED` | Formal employment offer terms extended to an authenticated candidate. |
| **Normalized Estimate** | `NormalizedCompensationDto` | `SYSTEM_COMPUTED` | Standardized annual/monthly equivalents based on explicit, documented assumptions. |
| **Candidate Notes** | `CandidateSavedComparison` | `CANDIDATE_ENTERED` | Private candidate assumptions or notes; cannot overwrite employer data. |

---

## 2. Compensation Components Decomposition

```
[Total Compensation Package]
         |
         +---> Fixed Compensation (Guaranteed Base Cash)
         |       - Contractual base salary / hourly wage
         |       - Recurring pay period (hourly, monthly, annual)
         |
         +---> Variable Compensation (Performance Incentives)
         |       - Annual target bonus, commission, incentives
         |       - Conditional / performance-contingent (NOT guaranteed)
         |
         +---> One-Time Cash (Year 1 Only)
         |       - Signing / joining bonus, relocation grant
         |       - Non-recurring in subsequent years; subject to retention clawbacks
         |
         +---> Equity Compensation (Long-term Non-Cash)
         |       - Stock options, RSUs, vesting schedule, cliff
         |       - Tracked separately; excluded from immediate cash totals
         |
         +---> Benefits & Allowances (Non-Cash Perks)
                 - Health/dental insurance, retirement match, wellness
                 - Excluded from monetary salary totals
```

---

## 3. Pay-Period Normalization Rules

Standard conversion factors applied by the normalization engine:

| Pay Period | Factor to Annual | Working Assumptions Disclosed to Candidate |
| :--- | :--- | :--- |
| **HOURLY** | $\times 2,080$ | Standard full-time schedule (40 hours/week $\times$ 52 weeks = 2,080 hours/year). Overtime excluded. |
| **WEEKLY** | $\times 52$ | 52 calendar weeks per year. |
| **BI_WEEKLY**| $\times 26$ | 26 bi-weekly pay disbursements per year. |
| **MONTHLY** | $\times 12$ | 12 calendar months per year. |
| **ANNUAL** | $\times 1.0$ | Direct annual salary base. |

### Derived Cash Indicators:
1. **Guaranteed Annual Cash**:
   $$\text{Guaranteed Cash} = \text{Annual Base Min / Max}$$
2. **First-Year Estimated Cash (Min)**:
   $$\text{Year 1 Cash Min} = \text{Guaranteed Annual Cash Min} + \text{One-Time Sign-on Bonus}$$
3. **First-Year Estimated Cash (Max)**:
   $$\text{Year 1 Cash Max} = \text{Guaranteed Annual Cash Max} + \text{One-Time Sign-on Bonus} + \text{Variable Target Bonus}$$

---

## 4. Currency Comparison Guardrails

1. Original contractual currencies are strictly preserved (INR, USD, EUR, GBP, etc.).
2. When comparing records in the same currency: `currenciesMatch = true`.
3. When comparing records across different currencies:
   - `currenciesMatch = false`.
   - `crossCurrencyWarning`: `"Notice: Selected compensation records use different currencies (...). Direct numerical totals are not mathematically equivalent without live certified conversion rates."`
   - Prevents summing or equating raw numbers across denominations.

