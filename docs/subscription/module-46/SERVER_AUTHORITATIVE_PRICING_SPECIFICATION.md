# HirrApp Module 46: Unified Subscription Checkout & Plan Selection UI
## Server-Authoritative Pricing & Financial Integrity Specification

### 1. Fundamental Principle of Financial Authority

In HirrApp's billing architecture, the client browser is treated as an untrusted, presentation-only layer. Under no circumstances does the backend accept, trust, or persist client-supplied prices, discount values, tax rates, or currency codes.

All payable amounts are calculated server-side in `CheckoutOrchestrationServiceImpl` using immutable, versioned pricing catalogs, strict promotion engine rules, and jurisdiction-based tax engines.

---

### 2. Pricing Resolution Engine & Mathematical Formulation

#### 2.1 Base Price & Interval Resolution
Given a plan $P$ and billing interval $I$:
- When $I = \text{MONTHLY}$:
  $$\text{BasePrice} = P.\text{basePrice}$$
- When $I = \text{ANNUAL}$:
  An authoritative 20% annual discount multiplier is applied:
  $$\text{BasePrice}_{\text{annual}} = P.\text{basePrice} \times 12 \times 0.80$$

#### 2.2 Seat Quantity Multiplier
For company plans supporting multiple team seats ($S \ge 1$):
- Base subtotal before promotions is calculated as:
  $$\text{Subtotal} = \text{BasePrice} \times S$$
- For individual plans, $S$ is strictly clamped to $1$.

#### 2.3 Promotional Discount Calculation (Non-Burning Preview)
When a coupon code $C$ is supplied:
1. The coupon engine verifies existence, active status, expiration date, and customer eligibility.
2. In `previewCheckout()`, coupon validation is non-burning (i.e. does not decrement remaining usage counts).
3. If valid, the discount is evaluated:
   - **Percentage Discount**:
     $$\text{Discount} = \text{Subtotal} \times \left(\frac{C.\text{percentage}}{100}\right)$$
   - **Fixed Amount Discount**:
     $$\text{Discount} = \min(\text{Subtotal}, C.\text{fixedAmount})$$
4. Discounted subtotal:
   $$\text{DiscountedSubtotal} = \max(0, \text{Subtotal} - \text{Discount})$$

#### 2.4 Jurisdiction-Aware Tax Calculation
1. If the plan is taxable, the tax engine determines the tax rate $\tau$ based on the billing account's country/region:
   $$\text{TaxAmount} = \text{DiscountedSubtotal} \times \tau$$
2. Tax rounding follows `BigDecimal.setScale(2, RoundingMode.HALF_UP)`.

#### 2.5 Final Payable Amount
The final payable amount is strictly:
$$\text{PayableAmount} = \text{DiscountedSubtotal} + \text{TaxAmount}$$

If $\text{PayableAmount} = 0$ (e.g. 100% coupon discount or free plan), the payment gateway order creation is skipped, and direct zero-payable activation occurs without requiring credit card interaction.

---

### 3. API Contract: Checkout Preview

#### Endpoint: `POST /api/v1/billing/checkouts/preview`

##### Request Payload:
```json
{
  "planId": "b8f04c60-a23d-4c3e-8bc7-6060c2834b6b",
  "planVersionId": "1.0.0",
  "billingInterval": "ANNUAL",
  "billingAccountId": "0a1b2c3d-4e5f-6a7b-8c9d-0e1f2a3b4c5d",
  "seatQuantity": 5,
  "couponCode": "LAUNCH20",
  "currency": "INR"
}
```

##### Response Payload:
```json
{
  "planId": "b8f04c60-a23d-4c3e-8bc7-6060c2834b6b",
  "planName": "Recruiter Growth",
  "billingInterval": "ANNUAL",
  "currency": "INR",
  "seatQuantity": 5,
  "basePrice": 15264.00,
  "seatAmount": 76320.00,
  "subtotal": 76320.00,
  "discountAmount": 15264.00,
  "taxAmount": 10990.08,
  "finalPayableAmount": 72046.08,
  "taxRatePercentage": 18.00,
  "couponCode": "LAUNCH20",
  "couponValid": true,
  "couponMessage": "Coupon 'LAUNCH20' applied successfully: 20% discount",
  "trialPeriodDays": 0,
  "requiresPayment": true
}
```

---

### 4. Integrity Protection Against Attack Vectors

| Attack Vector | Client-Side Tampering Attempt | Server-Authoritative Defense |
|---|---|---|
| **Price Tampering** | Manipulates DOM or JS state to post `basePrice: 1.00`. | The `CreateCheckoutSessionRequest` does not even accept a price parameter. Price is resolved solely via `planRepository.findById()`. |
| **Interval Mismatch** | Claims `ANNUAL` duration while posting `MONTHLY` price. | Price resolution derives interval directly from the authoritative enum and recalculates using the server multiplier. |
| **Seat Overflow** | Posts `seatQuantity: -5` or `seatQuantity: 99999`. | Validated against plan minimums ($S \ge 1$) and maximum allowed seats ($S \le P.\text{maxSeats}$). Negative/zero values trigger `ValidationException`. |
| **Expired Coupon Injection** | Submits an expired coupon code in checkout request. | Full re-validation in `createCheckoutSession()` ensures expired or exhausted coupons are rejected even if valid during preview. |
| **Currency Tampering** | Submits `USD` for an `INR` plan catalog. | Backend checks currency against plan catalog currency; defaults to plan's designated currency. |
