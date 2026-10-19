# Module 32: Company Seats, Members & Subscription Allocation Engine - API Specification

## Base URLs
- **Customer / Organization Admin**: `/api/v1/billing/company/{companyId}/seats`
- **Platform Super Admin**: `/api/v1/billing/admin/seats` & `/api/super-admin/billing/seats`

---

## 1. Company Seat Inventory & Allocation Endpoints

### 1.1 Get Seat Inventory
- **Method & Path**: `GET /api/v1/billing/company/{companyId}/seats/inventory`
- **Security**: Authenticated `COMPANY_OWNER`, `COMPANY_ADMIN`, or Platform Super Admin.
- **Success Response (200 OK)**:
```json
{
  "success": true,
  "message": "Seat inventory retrieved successfully",
  "data": {
    "companyId": 100,
    "companyName": "Acme Corp",
    "billingAccountId": 45,
    "subscriptionId": 80,
    "planName": "Pro Tier",
    "planTier": "PRO",
    "totalSeats": 10,
    "allocatedSeats": 3,
    "reservedSeats": 1,
    "availableSeats": 6,
    "suspendedSeats": 0,
    "isUnlimited": false,
    "isOverAllocated": false,
    "overAllocatedCount": 0,
    "reserveInvitationSeats": true,
    "customSeatLimit": null,
    "utilizationPercentage": 40.0,
    "allocationPolicy": "RESERVE_INVITATIONS_STRICT"
  }
}
```

### 1.2 List Allocations
- **Method & Path**: `GET /api/v1/billing/company/{companyId}/seats/allocations?status={ALLOCATED|RELEASED|REVOKED|SUSPENDED}`
- **Security**: Authenticated Company Owner / Admin.
- **Success Response (200 OK)**:
```json
{
  "success": true,
  "message": "Seat allocations retrieved successfully",
  "data": [
    {
      "id": 1,
      "companyId": 100,
      "companyMemberId": 10,
      "userId": 3,
      "memberName": "Charlie Recruiter",
      "memberEmail": "recruiter1@acme.com",
      "memberRole": "RECRUITER",
      "seatType": "RECRUITER_SEAT",
      "status": "ALLOCATED",
      "allocatedAt": "2026-10-18T10:30:00",
      "allocatedByEmail": "owner@acme.com"
    }
  ]
}
```

### 1.3 Allocate Seat to Member
- **Method & Path**: `POST /api/v1/billing/company/{companyId}/seats/allocate`
- **Request Body**:
```json
{
  "companyMemberId": 10,
  "seatType": "RECRUITER_SEAT",
  "notes": "Q4 expansion allocation"
}
```
- **Responses**:
  - `201 Created`: Allocation created and audit history recorded.
  - `400 Bad Request`: Ineligible member or duplicate active allocation (`DuplicateSeatAllocationException`).
  - `409 Conflict`: Capacity exhausted (`SeatCapacityExceededException`).

### 1.4 Release Seat
- **Method & Path**: `POST /api/v1/billing/company/{companyId}/seats/allocations/{allocationId}/release`
- **Request Body**:
```json
{
  "reason": "Team transition"
}
```
- **Success Response (200 OK)**: Seat released and seat capacity returned to available pool.

### 1.5 Reassign Seat
- **Method & Path**: `POST /api/v1/billing/company/{companyId}/seats/allocations/{allocationId}/reassign`
- **Request Body**:
```json
{
  "targetCompanyMemberId": 20,
  "reason": "Role transition",
  "notes": "Handover completed"
}
```
- **Success Response (200 OK)**: Existing allocation released, new allocation created for target member.

### 1.6 List Eligible Members
- **Method & Path**: `GET /api/v1/billing/company/{companyId}/seats/eligible-members`
- **Success Response (200 OK)**: Returns list of members with active allocation flags.

### 1.7 Allocation Audit History
- **Method & Path**: `GET /api/v1/billing/company/{companyId}/seats/history`
- **Success Response (200 OK)**: Returns chronological allocation audit events.

---

## 2. Platform Super Admin Endpoints

### 2.1 Seat Directory
- **Method & Path**: `GET /api/v1/billing/admin/seats/directory?search={q}&overAllocated={bool}&page=0&size=20`
- **Security**: Platform Super Admin (`hasRole('ADMIN')`).

### 2.2 Company Seat Operational Details
- **Method & Path**: `GET /api/v1/billing/admin/seats/company/{companyId}`
- **Security**: Platform Super Admin.

### 2.3 Adjust Custom Seat Limit
- **Method & Path**: `POST /api/v1/billing/admin/seats/company/{companyId}/adjust-limit`
- **Request Body**:
```json
{
  "newSeatLimit": 25,
  "reason": "Enterprise custom contract addendum"
}
```
- **Success Response (200 OK)**: Policy updated and logged under `CAPACITY_ADJUSTED`.
