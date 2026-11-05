# HirrApp API Platform Overview

## 1. Base URL & Environments
* **Local Development**: `http://localhost:8080/api`
* **Staging Environment**: `https://staging-api.hyrrapp.internal/api`
* **Production Environment**: `https://api.hyrrapp.internal/api`

## 2. Standard Request & Response Envelopes
All successful responses return a structured response payload:
```json
{
  "success": true,
  "timestamp": "2026-11-03T19:00:00Z",
  "data": { ... },
  "metadata": {
    "page": 1,
    "size": 20,
    "totalElements": 150,
    "totalPages": 8
  }
}
```

## 3. Content Negotiation & Encoding
* Default Content-Type: `application/json; charset=UTF-8`
* Accept Header: `application/json`
* Character Encoding: UTF-8 strictly required across all mutation endpoints.
