# HUSP Module 48 — Frontend Error Handling and UX Behavior

## 1. Executive Summary

This document reviews how backend error responses, status codes, and partial results from HUSP Module 48 are mapped into frontend UX contracts. The frontend interfaces across Candidate, Recruiter, Hiring Manager, Interviewer, Company Admin, Company Owner, and Super Admin workspaces are designed to present honest, actionable feedback without revealing raw stack traces or internal infrastructure details.

---

## 2. API Response Contract Mapping

All HUSP API endpoints return the standardized `ApiResponse<T>` envelope:

```json
{
  "success": false,
  "code": "SEARCH_EXECUTION_UNAVAILABLE",
  "message": "Search execution timed out while communicating with search engine",
  "data": null
}
```

| HTTP Status | Error Code (`code`) | Client Condition | Frontend UI / UX Handling Behavior |
| :---: | :---: | :---: | :---: |
| **400** | `VALIDATION_ERROR` / `INVALID_PARAMETER` | Malformed query, invalid sort key, negative page index | Renders inline validation feedback under the search input field. Highlights invalid parameters. |
| **401** | `UNAUTHORIZED` | Expired or absent JWT session | Redirects user to login dialog with preserved search URL for post-authentication return. |
| **403** | `ACCESS_DENIED` | Cross-tenant probe, role mismatch (e.g. Candidate searching internal documents) | Displays honest "Access Restricted" alert with clear explanation of required role. Never fabricates empty data. |
| **404** | `RESOURCE_NOT_FOUND` | Missing facet, saved search, or entity ID | Displays "Requested search criteria or record was not found." |
| **503** | `SEARCH_EXECUTION_UNAVAILABLE` | OpenSearch outage, circuit breaker tripped, bulkhead saturated | Displays friendly service degradation banner: "Search is temporarily unavailable. Our engineers are restoring service. Please try again shortly." Provides a manual "Retry" button. |

---

## 3. Truthful Distinction Between Zero Matches and System Failures

A critical UX requirement of HUSP is eliminating misleading empty states:

| Scenario | Backend Contract | Frontend UX Display |
| :--- | :--- | :--- |
| **Zero Matches Found** | `HTTP 200 OK`<br/>`totalCount: 0`<br/>`items: []` | Renders honest Empty State: *"No results found matching 'xyz'. Try adjusting your filters or spelling."* |
| **Engine Outage / Timeout** | `HTTP 503 SERVICE_UNAVAILABLE`<br/>`success: false` | Renders Alert Banner: *"Search service currently unavailable. Please try again in a few moments."* (Never displays "0 results found"). |
| **Partial Domain Failure** | `HTTP 200 OK`<br/>`status: PARTIAL_SUCCESS`<br/>`partialResults: true` | Renders available domain tabs normally (e.g. Jobs, Companies) with an advisory indicator on degraded tabs: *"Candidate search is temporarily slow or unavailable."* |

---

## 4. Frontend Retry Storm Prevention

To prevent clients from overwhelming the backend during an outage:
1. Automated poll retries in frontend code apply exponential backoff (1s, 2s, 4s) with randomized jitter.
2. Search-as-you-type inputs enforce a 300ms debounce window before dispatching API requests.
3. The UI disables the "Retry" button for 2 seconds after being clicked to prevent rapid manual double-clicking.

