# Discount Rules & Mathematical Calculations Specification — Module 10

## HirrApp Subscription Platform — Module 10

### 1. Mathematical Formulas & Precision Rules

#### A. Strict Monetary Precision
All monetary operations must adhere to the following principles:
- **Zero Floating-Point Arithmetic**: `float` and `double` primitives are strictly forbidden. All pricing inputs, discounts, and payable totals utilize `java.math.BigDecimal`.
- **Rounding Mode**: `RoundingMode.HALF_UP` is enforced for all intermediate division and final scale adjustments.
- **Scale**: Fixed scale of 2 decimal places (`0.00`).

---

### 2. Discount Types

#### 2.1 Percentage Discount (`PERCENTAGE`)
The raw discount is calculated as:
$$\text{rawDiscount} = \text{round}\left( \frac{\text{eligibleAmount} \times \text{discountValue}}{100}, 2 \right)$$

If a maximum cap ($\text{maxDiscountAmount}$) is configured:
$$\text{appliedDiscount} = \min(\text{rawDiscount}, \text{maxDiscountAmount})$$

Otherwise:
$$\text{appliedDiscount} = \text{rawDiscount}$$

The final payable amount is:
$$\text{finalAmount} = \max(\text{eligibleAmount} - \text{appliedDiscount}, 0.00)$$

**Example:**
- Eligible plan price: ₹2,000.00
- Coupon: 20% off with ₹500 cap
- Raw Discount: $\frac{2000.00 \times 20}{100} = ₹400.00$
- Applied Discount: $\min(400.00, 500.00) = ₹400.00$
- Final Amount: $2000.00 - 400.00 = ₹1,600.00$

#### 2.2 Fixed Amount Discount (`FIXED_AMOUNT`)
The applied discount is:
$$\text{appliedDiscount} = \min(\text{discountValue}, \text{eligibleAmount})$$

The final payable amount is:
$$\text{finalAmount} = \max(\text{eligibleAmount} - \text{appliedDiscount}, 0.00)$$

**Rules:**
- Currency matching is mandatory (e.g., INR discount cannot be applied to a USD purchase).
- The applied discount cannot exceed the eligible purchase amount. The payable amount can reach ₹0.00 (100% discount), but can never become negative.

---

### 3. Duration Policies

1. `ONCE`: Applied strictly to the checkout transaction or the initial billing period. Recurring renewal cycles automatically revert to the published plan catalog price.
2. `RECURRING`: Applied for a specified number of consecutive billing cycles ($\text{durationInMonths}$). Tracked via redemption ledger metadata.
3. `FOREVER`: Applied to the subscription indefinitely across all renewal cycles until explicitly removed or canceled.

---

### 4. Eligibility Restrictions Matrix

| Restriction Field | Scope | Evaluation Rule |
| :--- | :--- | :--- |
| `status` | Global | Must equal `PUBLISHED`. Draft, disabled, or expired coupons are rejected immediately. |
| `valid_from` / `valid_until` | Temporal | Current server timestamp must fall within $[\text{validFrom}, \text{validUntil}]$. |
| `min_purchase_amount` | Purchase | Subtotal before discount must be $\ge \text{minPurchaseAmount}$. |
| `applicable_plan_ids` | Plan Catalog | If specified, the selected plan ID must be in the comma-separated whitelist. |
| `applicable_interval` | Billing Schedule | If specified, must match the subscription's interval (`MONTHLY`, `ANNUAL`, etc.). |
| `applicable_audience` | Tenant Scope | If specified, must match the billing account's audience (`INDIVIDUAL_USER` vs `COMPANY`). |
| `first_time_customer_only` | Customer History | If `true`, the account must have 0 historical subscriptions in `billing_subscriptions`. |
| `global_redemption_limit` | Ceiling | Total finalized + active reservations must be $< \text{globalRedemptionLimit}$. |
| `per_customer_redemption_limit` | Anti-Abuse | Total redemptions for this account must be $< \text{perCustomerRedemptionLimit}$. |
