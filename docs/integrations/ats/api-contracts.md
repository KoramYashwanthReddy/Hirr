# MODULE 45 — API Contracts & Event Specifications

### 1. Integration Management Endpoints

| Method | Endpoint | Description | Auth Required |
|:---|:---|:---|:---|
| `GET` | `/api/v1/integrations/catalog` | Discover all available external provider templates | `COMPANY_ADMIN`, `ADMIN`, `SUPER_ADMIN` |
| `GET` | `/api/v1/integrations/instances` | List tenant's configured integrations | `COMPANY_ADMIN`, `RECRUITER` |
| `POST` | `/api/v1/integrations/instances` | Create new integration instance | `COMPANY_ADMIN` |
| `GET` | `/api/v1/integrations/instances/{id}` | Retrieve integration instance details | `COMPANY_ADMIN`, `RECRUITER` |
| `POST` | `/api/v1/integrations/instances/{id}/status` | Transition lifecycle state (`DISABLED`, `CONNECTED`, etc.) | `COMPANY_ADMIN` |
| `POST` | `/api/v1/integrations/adapters/{providerId}/test-connection` | Test provider connectivity with supplied credentials | `COMPANY_ADMIN` |

### 2. Webhook Subscriptions Endpoints

| Method | Endpoint | Description | Auth Required |
|:---|:---|:---|:---|
| `GET` | `/api/webhooks` | List registered webhook endpoints | `COMPANY_ADMIN`, `ADMIN` |
| `POST` | `/api/webhooks` | Register new webhook subscription (with SSRF validation) | `COMPANY_ADMIN` |
| `GET` | `/api/webhooks/{id}` | Get webhook endpoint details | `COMPANY_ADMIN` |
| `PUT` | `/api/webhooks/{id}` | Update URL or subscribed event filters | `COMPANY_ADMIN` |
| `POST` | `/api/webhooks/{id}/rotate-secret` | Rotate HMAC-SHA256 signing secret | `COMPANY_ADMIN` |
| `DELETE` | `/api/webhooks/{id}` | Archive/delete webhook endpoint | `COMPANY_ADMIN` |

### 3. Inbound Webhooks & Recovery Endpoints

| Method | Endpoint | Description | Auth Required |
|:---|:---|:---|:---|
| `POST` | `/api/v1/integrations/webhooks/inbound/{provider}` | Public inbound receiver for ATS/HR callbacks | Public (HMAC Verified) |
| `GET` | `/api/webhooks/recovery/dead-letters` | List exhausted webhook deliveries | `COMPANY_ADMIN`, `ADMIN` |
| `POST` | `/api/webhooks/recovery/dead-letters/{id}/replay` | Manually replay exhausted delivery | `COMPANY_ADMIN`, `ADMIN` |

### 4. Canonical Outbound Webhook Event Envelope

```json
{
  "id": "evt-b87c4efa-9107-4e",
  "delivery_id": "deliv-20164555",
  "type": "JOB_POSTING_CREATED",
  "schema_version": "1",
  "created_at": "2026-10-25T10:45:00Z",
  "data": {
    "jobId": "job-1001",
    "jobTitle": "Principal Cloud Architect",
    "companyId": 101,
    "status": "PUBLISHED"
  }
}
```

#### Transmitted Headers:
- `X-Hyrr-Event-Id`: `evt-b87c4efa-9107-4e`
- `X-Hyrr-Delivery-Id`: `deliv-20164555`
- `X-Hyrr-Signature`: `v1=a1b2c3d4e5f6...` (HMAC-SHA256 hex)
- `X-Hyrr-Timestamp`: `1792924500`
- `Content-Type`: `application/json`
