# HirrApp Module 22: Invoice Lifecycle & Calculation Rules

## 1. Invoice Lifecycle States

Module 22 decouples invoice document status from payment transaction status.

```
+---------+         Finalize          +-----------+         Issue          +----------+
|  DRAFT  | ------------------------> | FINALIZED | ---------------------> |  ISSUED  |
+---------+                           +-----------+                        +----------+
     |                                                                           |
     |                                          +--------------------------------+
     |                                          |                                |
     v                                          v                                v
+---------+                            +-----------------+              +-----------------+
|  VOID   | <--- (Administrative) ---- | PAYMENT_PENDING |              |      PAID       |
+---------+                            +-----------------+              +-----------------+
                                                |                                |
                                                v                                v
                                       +-----------------+              +-----------------+
                                       |     OVERDUE     |              | PARTIALLY_PAID  |
                                       +-----------------+              +-----------------+
```

### State Semantics
* `DRAFT`: Pro-forma calculation stage before authoritative commitment.
* `FINALIZED`: Mathematical totals locked, snapshot created, and sequential invoice number assigned.
* `ISSUED`: Legally released to customer billing account.
* `PAYMENT_PENDING`: Awaiting settlement from payment gateway or offline transfer.
* `PAID`: Completely satisfied (`amountDue == 0.00`).
* `PARTIALLY_PAID`: Settlement received less than `totalAmount` (`0 < amountPaid < totalAmount`).
* `OVERDUE`: Grace period expired without payment.
* `VOID`: Explicitly cancelled with documented justification before payment.
* `CANCELLED` / `UNCOLLECTIBLE`: Bad debt or write-off status.

---

## 2. Server-Authoritative Calculation Engine

Calculations are executed strictly in Java using `java.math.BigDecimal` with `RoundingMode.HALF_UP` to prevent floating-point drift.

### Mathematical Formulation:
1. **Line Gross Amount**:
   $$\text{grossAmount} = \text{unitPrice} \times \text{quantity}$$
2. **Line Discount**:
   $$\text{lineDiscount} = \min(\text{grossAmount}, \text{lineDiscountAmount})$$
3. **Line Taxable Amount**:
   $$\text{taxableAmount} = \text{grossAmount} - \text{lineDiscount}$$
4. **Line Tax Amount**:
   $$\text{lineTax} = \text{round}\left(\frac{\text{taxableAmount} \times \text{taxRate}}{100}, 2\right)$$
5. **Line Net Total**:
   $$\text{netTotal} = \text{taxableAmount} + \text{lineTax}$$
6. **Invoice Subtotal**:
   $$\text{subtotal} = \sum \text{grossAmount}$$
7. **Invoice Discount Total**:
   $$\text{totalDiscount} = \min\left(\text{subtotal}, \sum \text{lineDiscount} + \text{invoiceDiscount}\right)$$
8. **Invoice Taxable Subtotal**:
   $$\text{taxableSubtotal} = \text{subtotal} - \text{totalDiscount}$$
9. **Invoice Total**:
   $$\text{totalAmount} = \max\left(0.00, \text{taxableSubtotal} + \sum \text{lineTax} + \text{additionalCharges} - \text{creditsApplied}\right)$$
10. **Outstanding Amount Due**:
    $$\text{amountDue} = \max\left(0.00, \text{totalAmount} - \text{amountPaid} + \text{amountRefunded}\right)$$

---

## 3. Refund & Adjustment Policy

- In accordance with standard corporate accounting, refunds never overwrite the `totalAmount` of an issued invoice.
- Refunds increment `amountRefunded` and proportionately increase `amountDue`.
- If `amountRefunded >= amountPaid`, payment status is set to `REFUNDED`.
- If `0 < amountRefunded < amountPaid`, payment status is set to `PARTIALLY_REFUNDED`.
