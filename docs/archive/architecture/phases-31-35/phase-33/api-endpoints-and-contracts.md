# Module 33 — REST API Endpoints & Request/Response Contracts

## 1. Endpoint Summary

| Method | Endpoint | Authorization | Description |
|---|---|---|---|
| `GET` | `/api/v1/workflows/catalog` | Authenticated | Lists supported triggers, actions, and unsupported types |
| `GET` | `/api/v1/workflows` | Authenticated | Lists accessible workflows for authenticated tenant/user |
| `GET` | `/api/v1/workflows/{id}` | Authenticated | Fetches single workflow details |
| `POST` | `/api/v1/workflows` | Authenticated | Creates a new workflow in `DRAFT` status |
| `PUT` | `/api/v1/workflows/{id}` | Authenticated | Updates workflow (increments version; rejected if active) |
| `POST` | `/api/v1/workflows/validate` | Authenticated | Validates definition without saving |
| `POST` | `/api/v1/workflows/{id}/lifecycle` | Authenticated | Transitions workflow lifecycle status |
| `POST` | `/api/v1/workflows/{id}/dry-run` | Authenticated | Runs dry-run simulation for workflow `{id}` |
| `POST` | `/api/v1/workflows/dry-run` | Authenticated | Runs ad-hoc dry-run simulation |
| `GET` | `/api/v1/workflows/emergency/status` | Authenticated | Returns live emergency control status |
| `POST` | `/api/v1/workflows/emergency/control` | Authenticated | Updates kill switch state (with audit log) |
| `GET` | `/api/v1/workflows/emergency/audit` | Authenticated | Lists immutable emergency audit history |
| `GET` | `/api/v1/workflows/{id}/executions` | Authenticated | Lists past execution history |
| `POST` | `/api/v1/workflows/{id}/executions/{execId}/retry` | Authenticated | Manually reschedules execution |

## 2. Request & Response Samples

### 2.1 Dry-Run Simulation Request
`POST /api/v1/workflows/5/dry-run`
```json
{
  "workflowId": 5,
  "eventType": "APPLICATION_CREATED",
  "payload": {
    "applicationId": 1024,
    "matchScore": 92,
    "stage": "SCREENING"
  }
}
```

### 2.2 Dry-Run Response (`WorkflowDryRunResultDto`)
```json
{
  "success": true,
  "data": {
    "workflowId": 5,
    "workflowName": "Notify High Fit Candidate",
    "workflowVersion": 1,
    "eventType": "APPLICATION_CREATED",
    "triggerMatched": true,
    "conditionsMatched": true,
    "conditionDetails": [
      {
        "field": "matchScore",
        "operator": "GREATER_THAN",
        "targetValue": 80,
        "actualValue": "92",
        "matched": true
      }
    ],
    "proposedAction": "CREATE_NOTIFICATION",
    "proposedActionPayload": {
      "channel": "IN_APP"
    },
    "simulatedSideEffects": [
      "Simulated Action: CREATE_NOTIFICATION",
      "Simulated Notification/Dispatch: Zero emails, SMS, or pushes transmitted (Side-effect guard active)",
      "Simulated Mutation: Zero database recruitment state changes committed",
      "Simulated Entitlement: Zero subscription quotas consumed"
    ],
    "prohibitedSideEffectsPrevented": true,
    "overallStatus": "MATCHED",
    "validationErrors": []
  }
}
```

