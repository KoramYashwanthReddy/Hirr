# Financial Policy & Proration Specification — Module 09

## 1. Plan Ordering & Commercial Hierarchy
HirrApp determines plan rank using explicit rules:
1. **Audience Check**: Current subscriber audience must strictly match target plan audience (`INDIVIDUAL_USER` == `INDIVIDUAL_USER`, `COMPANY` == `COMPANY`). Cross-audience changes throw `PlanChangeValidationException`.
2. **Explicit Display Order**: If `targetPlan.displayOrder != currentPlan.displayOrder`, higher order denotes an `UPGRADE`, lower order denotes a `DOWNGRADE`.
3. **Price Comparison Fallback**: If display orders are equal, target price vs current price determines `UPGRADE` (target > current), `DOWNGRADE` (target < current), or `SAME_TIER_CROSSGRADE` (target == current).
4. **Billing Interval**: If plan ID is identical but interval differs, classified as `INTERVAL_CHANGE`.

---

## 2. Timing Policies

| Change Type | Default Timing Policy | Rationale |
|---|---|---|
| **UPGRADE** | `IMMEDIATE` | Customer immediately unlocks higher tier limits and premium features. |
| **DOWNGRADE** | `SCHEDULED_AT_RENEWAL` | Customer retains paid entitlements until cycle end; lower price activates at next billing boundary without confusing partial cash refunds. |
| **SAME_TIER_CROSSGRADE** | `IMMEDIATE` | Immediate transition with net difference adjustment. |
| **INTERVAL_CHANGE** | `SCHEDULED_AT_RENEWAL` | Preserves paid cycle through renewal boundary, changing interval at next cycle anchor. |

*Note: Immediate downgrade can be explicitly requested, in which case any unused plan value generates internal account credit (never synthetic cash refunds).*

---

## 3. Deterministic Proration Formula

For an immediate plan change evaluated at timestamp $T_{eval}$:

### 1. Elapsed & Remaining Time
$$T_{total} = \text{seconds between } T_{start} \text{ and } T_{end}$$
$$T_{remaining} = \begin{cases} 
T_{total} & \text{if } T_{eval} \le T_{start} \\
0 & \text{if } T_{eval} \ge T_{end} \\
\text{seconds between } T_{eval} \text{ and } T_{end} & \text{otherwise}
\end{cases}$$

### 2. Remaining Fraction
$$F_{rem} = \frac{T_{remaining}}{T_{total}} \quad (\text{scale 8, HALF\_UP})$$

### 3. Monetary Proration
$$\text{Prorated Unused Amount} = \text{round}_2(P_{current} \times F_{rem})$$
$$\text{Prorated Target Charge} = \text{round}_2(P_{target} \times F_{rem})$$

### 4. Net Adjustment
$$\text{If } \text{Prorated Target Charge} \ge \text{Prorated Unused Amount}:$$
$$\text{Net Amount Due} = \text{Prorated Target Charge} - \text{Prorated Unused Amount}$$
$$\text{Credit Amount} = 0.00$$

$$\text{If } \text{Prorated Target Charge} < \text{Prorated Unused Amount}:$$
$$\text{Net Amount Due} = 0.00$$
$$\text{Credit Amount} = \text{Prorated Unused Amount} - \text{Prorated Target Charge}$$

---

## 4. Rounding & Currency Rules
- Strict `BigDecimal` representation with `scale = 2` and `RoundingMode.HALF_UP`.
- Currencies are ISO 4217 standard (e.g., `INR`, `USD`). Cross-currency plan changes are explicitly rejected.
- Floating-point arithmetic (`double`, `float`) is strictly prohibited.
