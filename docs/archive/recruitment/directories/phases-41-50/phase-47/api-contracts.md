# API Contracts — Salary Transparency & Offer Comparison

## 1. Endpoints Overview

All endpoints are mapped under `/api/v1/salary-transparency` (with alias `/api/v1/candidate/salary-transparency`).

| Method | Path | Auth | Description |
| :--- | :--- | :--- | :--- |
| `GET` | `/job/{jobId}` | Public / Auth | Retrieve advertised compensation breakdown and normalization |
| `GET` | `/offer/{offerId}` | Candidate Auth | Retrieve personal offer compensation breakdown (ownership checked) |
| `POST` | `/compare` | Candidate Auth | Generate side-by-side comparison matrix for selected records |
| `GET` | `/saved-comparisons` | Candidate Auth | List candidate's saved comparison workspaces |
| `GET` | `/saved-comparisons/{id}` | Candidate Auth | Retrieve a saved comparison with dynamic canonical resolution |
| `POST` | `/saved-comparisons` | Candidate Auth | Save a comparison workspace |
| `PUT` | `/saved-comparisons/{id}` | Candidate Auth | Update saved comparison title or personal notes |
| `DELETE` | `/saved-comparisons/{id}` | Candidate Auth | Delete a saved comparison workspace |

---

## 2. Request & Response Schemas

### 2.1 Compare Selected Records (`POST /api/v1/salary-transparency/compare`)
**Request Body**:
```json
[
  { "sourceType": "JOB_ADVERTISEMENT", "sourceId": 101 },
  { "sourceType": "PERSONAL_OFFER", "sourceId": 201 }
]
```

**Response Body (`200 OK`)**:
```json
{
  "success": true,
  "message": "Compensation comparison matrix generated",
  "data": {
    "comparisonTitle": "Compensation Comparison",
    "candidateId": 501,
    "items": [
      {
        "sourceType": "JOB_ADVERTISEMENT",
        "sourceId": 101,
        "sourceLabel": "Employer Advertised Range",
        "title": "Staff Java Platform Engineer",
        "companyName": "Acme Enterprise",
        "currency": "INR",
        "payPeriod": "ANNUAL",
        "workArrangement": "Hybrid",
        "recordStatus": "ACTIVE",
        "completeness": "COMPLETE",
        "components": [
          {
            "category": "FIXED",
            "name": "Advertised Base Salary Range",
            "amount": 2400000.00,
            "amountMax": 3600000.00,
            "formattedAmount": "INR 2,400,000 - 3,600,000 / annual",
            "isGuaranteed": true,
            "provenance": "EMPLOYER_PROVIDED"
          }
        ],
        "normalized": {
          "payPeriod": "ANNUAL",
          "annualBaseMin": 2400000.00,
          "annualBaseMax": 3600000.00,
          "monthlyEquivalentMin": 200000.00,
          "monthlyEquivalentMax": 300000.00,
          "guaranteedAnnualCashMin": 2400000.00,
          "guaranteedAnnualCashMax": 3600000.00,
          "firstYearEstimatedCashMin": 2400000.00,
          "firstYearEstimatedCashMax": 3600000.00,
          "isNormalized": true
        }
      },
      {
        "sourceType": "PERSONAL_OFFER",
        "sourceId": 201,
        "sourceLabel": "Personal Employment Offer",
        "title": "Staff Java Platform Engineer",
        "companyName": "Acme Enterprise",
        "currency": "USD",
        "payPeriod": "ANNUAL",
        "recordStatus": "EXTENDED",
        "completeness": "COMPLETE",
        "normalized": {
          "payPeriod": "ANNUAL",
          "annualBaseMin": 160000.00,
          "annualBaseMax": 160000.00,
          "guaranteedAnnualCashMin": 160000.00,
          "firstYearEstimatedCashMin": 180000.00,
          "firstYearEstimatedCashMax": 210000.00
        }
      }
    ],
    "currenciesMatch": false,
    "crossCurrencyWarning": "Notice: Selected compensation records use different currencies (INR, USD). Direct numerical totals are not mathematically equivalent without live certified conversion rates."
  }
}
```

---

## 3. Error Responses

- `400 Bad Request`: Missing identifiers, exceeding 6 comparison items, or invalid pay period.
- `401 Unauthorized`: Missing authentication.
- `403 Forbidden / 401 Unauthorized`: Attempting to inspect an offer or saved comparison belonging to another candidate.
- `404 Not Found`: Job posting, offer, or saved comparison ID not found.

