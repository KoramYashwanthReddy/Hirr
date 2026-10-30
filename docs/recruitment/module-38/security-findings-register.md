# Security Findings & Vulnerability Register

## 1. Summary of Discovered Vulnerabilities

| Finding ID | Severity | CVSS v3.1 | Title | Status |
|---|---|---|---|---|
| `SEC-FIND-001` | Medium | 5.3 | Unhandled `ResponseStatusException` causing 500 Internal Error and Stack Trace Exposure | **RESOLVED** |

---

## 2. Detailed Finding: SEC-FIND-001

### Description
In `InterviewEvaluationEngineImpl`, an unauthorized user attempting to access peer interview scorecards before completing their own scorecard was rejected via `throw new ResponseStatusException(HttpStatus.FORBIDDEN, ...)`. 
However, `GlobalExceptionHandler` lacked an explicit handler for `ResponseStatusException`. As a result, the exception fell through to `handleGenericException(Exception.class)`, which logged an unexpected internal server error and returned an `HTTP 500 Internal Server Error` response instead of the intended `HTTP 403 Forbidden`.

### Impact
- Inaccurate HTTP status code masking authorization failures.
- Potential information leakage through server logs and exception wrapping.

### Remediation
Added explicit `@ExceptionHandler(ResponseStatusException.class)` to `GlobalExceptionHandler`:
```java
@ExceptionHandler(ResponseStatusException.class)
public ResponseEntity<ErrorResponse> handleResponseStatusException(ResponseStatusException ex, HttpServletRequest request) {
    ErrorResponse error = new ErrorResponse(
        LocalDateTime.now(),
        ex.getStatusCode().value(),
        ex.getStatusCode().toString(),
        ex.getReason() != null ? ex.getReason() : ex.getMessage(),
        request.getRequestURI()
    );
    return new ResponseEntity<>(error, ex.getStatusCode());
}
```

### Verification
Verified via `RecruitmentSecurityAndTenantIsolationVerificationTest#testCandidateCannotViewInterviewerScorecard`. The test now receives a clean `HTTP 403 Forbidden` response.\n