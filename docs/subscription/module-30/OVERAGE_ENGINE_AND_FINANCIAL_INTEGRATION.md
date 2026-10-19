# Module 30: Overage Engine & Financial Integration

## 1. Separation of Overage Evaluation and Payment Collection
Overage calculation is decoupled from payment collection:
$$\text{Raw Usage} \longrightarrow \text{Allowance Deduction} \longrightarrow \text{Overage Qty} \longrightarrow \text{Policy Pricing} \longrightarrow \text{Audited Overage Record} \longrightarrow \text{Invoice Generation}$$

Calculating overage does NOT automatically execute a credit card charge.

## 2. Overage Pricing Pipeline
1. **Quantity Calculation**:
   $$\text{Overage Quantity} = \max(0, \text{Net Usage} - \text{Total Effective Allowance})$$
2. **Billable Quantity & Rounding**:
   $$\text{Billable Quantity} = \max(\text{Overage Quantity}, \text{minBillableQuantity})$$
3. **Price Calculation**:
   $$\text{Total Charge} = \text{round}(\text{Billable Quantity} \times \text{unitPrice}, \text{scale} = 2, \text{RoundingMode.HALF\_UP})$$
4. **Cap Protection**:
   $$\text{Final Charge} = \min(\text{Total Charge}, \text{maxChargeCap})$$
5. **Approval Workflow**:
   - If `requiresAdminApproval == true`, status is `PENDING_APPROVAL`.
   - Authorized admins can inspect and approve via `POST /api/v1/billing/admin/usage/overages/{id}/approve`.

## 3. Financial Invoicing Integration (Module 22)
When an approved overage is invoiced via `POST /api/v1/billing/admin/usage/overages/{id}/invoice`:
- Coordinates with `InvoiceOrchestrationService.generateOrGetInvoice(...)`.
- Passes unique idempotency key `overage-inv-{overageId}`.
- Generates itemized invoice line item (`lineType = USAGE_OVERAGE`).
- Updates overage status to `INVOICED` and associates `invoiceId`.
