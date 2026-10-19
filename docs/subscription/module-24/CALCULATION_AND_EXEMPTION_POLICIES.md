# MODULE 24: CALCULATION ARITHMETIC & EXEMPTION POLICIES

---

### 1. Financial Arithmetic Invariants

- All calculations utilize Java `BigDecimal` with scale 2 for currency and scale 4 for tax rates.
- Rounding mode is strictly configured to `RoundingMode.HALF_UP`.
- Floating-point primitives (`float`, `double`) are prohibited.

---

### 2. Pricing Modes

#### A. Tax-Exclusive Pricing (`TAX_EXCLUSIVE`)
Used primarily in India (GST) and the United States (Sales Tax), where advertised prices exclude tax.

$$\text{Taxable Base} = \max(0, \text{Gross Amount} - \text{Discount Amount})$$

For each component $i$:
$$\text{Tax}_i = \text{round}\left(\text{Taxable Base} \times \frac{\text{Rate}_i}{100}, 2\right)$$

$$\text{Total Tax} = \sum \text{Tax}_i$$
$$\text{Final Total} = \text{Taxable Base} + \text{Total Tax}$$

#### B. Tax-Inclusive Pricing (`TAX_INCLUSIVE`)
Standard in consumer transactions across the United Kingdom, European Union, and Australia, where the displayed price includes value-added tax.

$$\text{Gross Taxable} = \max(0, \text{Gross Amount} - \text{Discount Amount})$$
$$\text{Total Tax} = \text{round}\left(\text{Gross Taxable} \times \frac{\text{Rate}}{100 + \text{Rate}}, 2\right)$$
$$\text{Taxable Base} = \text{Gross Taxable} - \text{Total Tax}$$
$$\text{Final Total} = \text{Gross Taxable}$$

---

### 3. Discounts and Prorations

When a coupon code, promotional discount, or proration adjustment is applied:
1. The authoritative discount amount is calculated first by the pricing/coupon engine.
2. The taxable base is reduced by the discount before tax is determined.
3. Tax is never calculated on undiscounted list prices when discounts have reduced the customer's actual payable liability.

---

### 4. B2B Reverse-Charge Mechanism

Where a transaction qualifies for reverse charge:
1. Jurisdiction must have `reverse_charge_supported = true`.
2. Rule must have `reverse_charge_eligible = true`.
3. Customer profile must be classified as `BUSINESS_B2B`.
4. Customer must have a validated tax identification number (e.g., GSTIN or VAT number) in `VERIFIED` status.

**Resulting Determination**:
- Total tax charged on invoice: `0.00`.
- Applied rule recorded with `is_reverse_charge = true`.
- Invoice provenance records explicit reverse charge notice:
  *"Reverse charge mechanism applies; customer is liable to account for tax in their jurisdiction."*

---

### 5. Statutory Exemptions

Exemptions are verified against customer profile certificates:
- Exemption certificate number must be non-empty.
- Expiration date (`exemption_expires_at`) must be unexpired at the transaction timestamp.
- Profile status must be `EXEMPT` or verified.
- Exemption reason and certificate ID are permanently snapshotted in the invoice and calculation record.
