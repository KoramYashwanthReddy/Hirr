# Standard Error Responses & Failure Registers

## 1. RFC 7807 Error Envelope
All error responses adhere to the standard Problem Details specification:
```json
{
  "type": "https://api.hyrrapp.internal/errors/RESOURCE_NOT_FOUND",
  "title": "Resource Not Found",
  "status": 404,
  "detail": "Job posting with ID 1042 was not found or has expired.",
  "instance": "/api/v1/jobs/1042",
  "errorCode": "ERR_JOB_404",
  "timestamp": "2026-11-03T19:00:00Z"
}
```

## 2. Common HTTP Status Codes
* `200 OK`: Request succeeded.
* `201 Created`: Resource successfully created.
* `400 Bad Request`: Validation failure or malformed payload.
* `401 Unauthorized`: Missing or invalid Bearer JWT.
* `403 Forbidden`: Insufficient role or tenant boundary violation.
* `404 Not Found`: Entity does not exist.
* `409 Conflict`: Business rule invariant or concurrency collision.
* `429 Too Many Requests`: Rate limit exceeded.
* `500 Internal Server Error`: Unhandled server exception (logged with traceId).
