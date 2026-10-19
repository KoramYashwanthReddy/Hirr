# API Specification — Module 10

## Coupons, Promotions & Discount Rule Engine

### 1. Customer-Facing Endpoints (`/api/v1/billing/coupons`)

#### 1.1 Validate Coupon Code
Validates coupon existence, status, temporal validity, audience restrictions, interval match, and per-customer limits against a prospective purchase.
- **Method / Path**: `POST /api/v1/billing/coupons/validate`
- **Security**: Authenticated customer (`ROLE_USER` or `ROLE_EMPLOYER_ADMIN`)
- **Request Body**:
```json
{
  "code": "WELCOME20",
  "planId": 2,
  "billingInterval": "ANNUAL",
  "purchaseAmount": 2000.00,
  "currency": "INR"
}
```
- **Response (`200 OK`)**:
```json
{
  "success": true,
  "data": {
    "valid": true,
    "code": "WELCOME20",
    "name": "Welcome 20% Discount",
    "discountType": "PERCENTAGE",
    "discountValue": 20.00,
    "originalAmount": 2000.00,
    "discountAmount": 400.00,
    "finalAmount": 1600.00,
    "currency": "INR",
    "duration": "ONCE",
    "durationInMonths": null,
    "rejectionReason": null
  }
}
```

#### 1.2 Preview Discounted Price
Generates an authoritative preview of the final payable amount before checkout.
- **Method / Path**: `POST /api/v1/billing/coupons/preview`
- **Security**: Authenticated customer
- **Response (`200 OK`)**: Same payload as `/validate`.

#### 1.3 Reserve Coupon for Checkout
Atomically claims a redemption slot with an expiration timer (15 minutes) and idempotency deduplication.
- **Method / Path**: `POST /api/v1/billing/coupons/reserve`
- **Security**: Authenticated customer
- **Request Body**:
```json
{
  "couponCode": "WELCOME20",
  "planId": 2,
  "purchaseAmount": 2000.00,
  "idempotencyKey": "CHK-IDEMP-8921"
}
```
- **Response (`200 OK`)**:
```json
{
  "success": true,
  "message": "Coupon successfully reserved for checkout",
  "redemption": {
    "redemptionKey": "RED-A87BC912",
    "couponId": 10,
    "couponCode": "WELCOME20",
    "billingAccountId": 500,
    "status": "RESERVED",
    "originalAmount": 2000.00,
    "discountAmount": 400.00,
    "finalAmount": 1600.00,
    "currency": "INR",
    "reservedAt": "2026-10-17T20:30:00",
    "expiresAt": "2026-10-17T20:45:00"
  }
}
```

#### 1.4 Release Coupon Reservation
Releases a reservation back to the available pool when checkout is canceled.
- **Method / Path**: `POST /api/v1/billing/coupons/release?redemptionKey=RED-A87BC912&reason=Customer+canceled`
- **Security**: Authenticated customer (enforces tenant ownership IDOR defense)
- **Response (`200 OK`)**:
```json
{
  "success": true,
  "message": "Coupon reservation successfully released"
}
```

#### 1.5 List Authenticated Customer Redemptions
Retrieves the caller's tenant-isolated redemption ledger.
- **Method / Path**: `GET /api/v1/billing/coupons/redemptions`
- **Security**: Authenticated customer
- **Response (`200 OK`)**:
```json
{
  "success": true,
  "count": 1,
  "redemptions": [
    {
      "redemptionKey": "RED-A87BC912",
      "couponCode": "WELCOME20",
      "status": "APPLIED",
      "originalAmount": 2000.00,
      "discountAmount": 400.00,
      "finalAmount": 1600.00,
      "appliedAt": "2026-10-17T20:32:00"
    }
  ]
}
```

---

### 2. SuperAdmin Endpoints (`/api/super-admin/billing/coupons`)

#### 2.1 Get Coupon Statistics
- **Method / Path**: `GET /api/super-admin/billing/coupons/stats`
- **Security**: `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`
- **Response (`200 OK`)**:
```json
{
  "success": true,
  "data": {
    "totalCoupons": 12,
    "publishedCoupons": 8,
    "draftCoupons": 3,
    "disabledCoupons": 1,
    "totalRedemptions": 142,
    "totalDiscountGranted": 56800.00
  }
}
```

#### 2.2 List & Filter Coupons
- **Method / Path**: `GET /api/super-admin/billing/coupons?status=PUBLISHED&search=WELCOME&page=0&size=15`
- **Security**: `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`

#### 2.3 Create Draft Coupon
- **Method / Path**: `POST /api/super-admin/billing/coupons`
- **Security**: `ROLE_ADMIN` or `ROLE_SUPER_ADMIN`
- **Request Body**:
```json
{
  "code": "FESTIVE25",
  "name": "Festive Season Discount",
  "description": "25% off annual subscriptions",
  "discountType": "PERCENTAGE",
  "discountValue": 25.00,
  "currency": "INR",
  "maxDiscountAmount": 1000.00,
  "minPurchaseAmount": 1000.00,
  "duration": "ONCE",
  "globalRedemptionLimit": 200,
  "perCustomerRedemptionLimit": 1,
  "applicableInterval": "ANNUAL",
  "firstTimeCustomerOnly": true
}
```

#### 2.4 Publish / Disable Coupon
- **Method / Path**: `POST /api/super-admin/billing/coupons/{id}/publish`
- **Method / Path**: `POST /api/super-admin/billing/coupons/{id}/disable`

#### 2.5 List Coupon Redemptions
- **Method / Path**: `GET /api/super-admin/billing/coupons/{id}/redemptions`
