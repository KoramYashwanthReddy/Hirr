# MODULE 46: CANONICAL COMMERCIAL RULES & SUBSCRIPTION SPECIFICATION

**Effective Date:** 2026-10-25  
**Version:** 1.0.0 (Authoritative)  
**System:** HirrApp Billing & Entitlement Engine  

---

## 1. Commercial Model Overview

HirrApp enforces a tiered commercial model bifurcated by audience:
1. **Organization / Company Workspaces:** Tailored for hiring organizations, recruiting teams, and enterprises.
2. **Individual Candidates / Job Seekers:** Tailored for talent seeking career acceleration, AI resume optimization, and priority matching.

The backend service is the sole authoritative source for plan pricing, quota ceilings, tax calculations, and feature access permissions.

---

## 2. Organization / Company Subscription Plans

### 2.1 Authoritative Posting & Seat Limits

| Plan Tier | Plan Code | Total Posting Allowance | Maximum Concurrent Active Jobs | Recruiter Seats | Candidate Searches | Advanced Analytics | ATS Integration |
|---|---|---|---|---|---|---|---|
| **Free** | `FREE` / `COMPANY_FREE` | **1** | **1** | 1 | 25 / mo | No | No |
| **Premium** | `PREMIUM` / `COMPANY_PREMIUM` | **15** | **5** (Approved 5–7 range) | 3 | 250 / mo | Yes | Standard |
| **Pro** | `PRO` / `COMPANY_PRO` | **30** | **15** (Approved 15–20 range) | 10 | 1,000 / mo | Yes | Advanced |
| **Enterprise** | `ENTERPRISE` | **Unlimited** (`-1`) | **Unlimited** (`-1`) | Unlimited (`-1`) | Unlimited (`-1`) | Custom | Custom Dedicated |

### 2.2 Definitions of Posting Quotas
- **Total Posting Allowance:** The maximum cumulative number of distinct job requisitions a company can create within a subscription billing cycle (or lifetime for Free tier). Deleting or archiving a job does NOT replenish total posting allowance.
- **Maximum Concurrent Active Jobs:** The maximum number of jobs that may simultaneously hold the status `ACTIVE` or `PUBLISHED`. When an active job is closed or archived, that concurrent slot becomes available again, provided the company has remaining Total Posting Allowance.

### 2.3 Pricing & Billing Periods (Company)
- **Free:** ₹0 / month.
- **Premium:** ₹4,999 / month (or ₹49,990 / year, representing a 2-month discount).
- **Pro:** ₹12,999 / month (or ₹129,990 / year).
- **Enterprise:** Custom contract pricing negotiated through sales.

---

## 3. Individual Candidate Plans

| Plan Tier | Plan Code | Price (Monthly) | Price (Yearly) | Included Features |
|---|---|---|---|---|
| **Free** | `FREE` / `CANDIDATE_FREE` | ₹0 | ₹0 | Public Profile, Basic Applications, Standard Job Search |
| **Pro** | `CANDIDATE_PRO` | ₹499 / mo | ₹4,990 / yr | AI Resume Insights, Unlimited Recruiter Messaging, Profile View Insights, Resume Parsing |
| **Premium** | `CANDIDATE_PREMIUM` | ₹1,499 / mo | ₹14,990 / yr | Everything in Pro + Career Coach AI, Direct Hiring Manager Intros, Priority Application Ranking, Verified Premium Talent Badge |

---

## 4. Tax & Financial Invariants

1. **Currency:** `INR` (Indian Rupee) as base currency.
2. **Precision:** All monetary amounts are handled via `java.math.BigDecimal` with a scale of 2 and `RoundingMode.HALF_UP`. Floating-point arithmetic (`float`, `double`) is strictly forbidden for financial calculations.
3. **Applicable Taxes:** Standard Indian Goods and Services Tax (GST) of 18% (9% CGST + 9% SGST for intra-state, 18% IGST for inter-state) applied to taxable domestic transactions based on customer billing state.
4. **Discounts & Coupons:** Validated server-side against expiration date, usage limits, and applicable tier constraints.

---

## 5. Upgrade, Downgrade & Cancellation Policies

1. **Upgrades:**
   - Effective **immediately**.
   - Proration credit calculated for unused time on the previous plan, subtracted from the new plan charge.
   - Entitlements and quotas are immediately expanded upon verified payment confirmation.
2. **Downgrades:**
   - Default: Scheduled at **period end** (`CANCEL_SCHEDULED` / renewal transition).
   - If requested immediately: Verified against destination plan limits. If existing active jobs or seats exceed destination limits, the downgrade requires manual archival or de-allocation first. Customer data is never deleted automatically.
3. **Cancellation:**
   - Takes effect at the end of the paid billing period.
   - Subscription remains `ACTIVE` until `renewalDate`, at which point it transitions to `EXPIRED` or falls back to `FREE`.
