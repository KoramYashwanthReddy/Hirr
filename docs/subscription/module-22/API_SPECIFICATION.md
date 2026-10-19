# HirrApp Module 22: REST API Specification

## 1. Customer Invoices Endpoints

Base Path: `/api/v1/billing/customer/invoices`  
Authorization: `isAuthenticated()` with `BillingOwnershipGuard` IDOR enforcement.

### 1.1 List Customer Invoices
- **Method**: `GET /api/v1/billing/customer/invoices`
- **Query Parameters**:
  - `companyId` (Optional `Long`): Target company billing account (validates active membership and `COMPANY_OWNER` or `COMPANY_ADMIN` role).
- **Response**: `200 OK`
```json
{
  "success": true,
  "message": "Invoices retrieved successfully",
  "data": [
    {
      "id": 101,
      "invoiceNumber": "INV-202610-00043",
      "billingAccountId": 15,
      "companyId": 4,
      "billingEventType": "SUBSCRIPTION_PAYMENT",
      "status": "PAID",
      "paymentStatus": "PAID",
      "invoiceDate": "2026-10-18T04:45:00",
      "dueDate": "2026-11-02T04:45:00",
      "currency": "INR",
      "totalAmount": 5898.82,
      "amountPaid": 5898.82,
      "amountDue": 0.00,
      "formattedTotal": "₹5,898.82",
      "pdfUrl": "/api/v1/billing/customer/invoices/101/download"
    }
  ]
}
```

### 1.2 Get Invoice Details & Snapshot
- **Method**: `GET /api/v1/billing/customer/invoices/{invoiceId}`
- **Security**: IDOR protected. User must own the invoice or hold admin role in owning company.
- **Response**: `200 OK` (includes itemized `lines` array and parsed `snapshot` object).

### 1.3 Download Invoice PDF
- **Method**: `GET /api/v1/billing/customer/invoices/{invoiceId}/download`
- **Headers**:
  - `Content-Type`: `application/pdf`
  - `Content-Disposition`: `inline; filename="Invoice-INV-202610-00043.pdf"`
- **Response**: `200 OK` with genuine `%PDF-1.4` binary stream.

---

## 2. Super Admin Invoices Endpoints

Base Path: `/api/v1/billing/admin/invoices`  
Authorization: `hasAnyRole('ADMIN', 'SUPER_ADMIN')`.

### 2.1 Get Financial Metrics
- **Method**: `GET /api/v1/billing/admin/invoices/metrics`
- **Response**:
```json
{
  "success": true,
  "data": {
    "totalInvoices": 142,
    "paidInvoices": 128,
    "pendingInvoices": 11,
    "overdueInvoices": 2,
    "voidedInvoices": 1,
    "failedGenerationInvoices": 0,
    "totalInvoicedAmount": 845000.00,
    "totalCollectedAmount": 792500.00,
    "outstandingAmount": 52500.00,
    "formattedTotalInvoiced": "₹845,000.00",
    "formattedTotalCollected": "₹792,500.00",
    "formattedOutstanding": "₹52,500.00"
  }
}
```

### 2.2 Filtered Invoices List
- **Method**: `GET /api/v1/billing/admin/invoices/list`
- **Query Parameters**:
  - `status` (`DRAFT`, `FINALIZED`, `ISSUED`, `PAID`, `OVERDUE`, `VOID`, etc.)
  - `paymentStatus` (`PAID`, `PENDING`, `PARTIALLY_PAID`, `REFUNDED`, `VOIDED`)
  - `search` (Invoice number, customer name, customer email)

### 2.3 Void Invoice
- **Method**: `POST /api/v1/billing/admin/invoices/{id}/void`
- **Body**:
```json
{
  "reason": "Administrative billing correction requested by client organization"
}
```

### 2.4 Regenerate Invoice Document
- **Method**: `POST /api/v1/billing/admin/invoices/{id}/regenerate-pdf`
- Re-renders PDF deterministically from the immutable persisted snapshot without altering historical amounts.
