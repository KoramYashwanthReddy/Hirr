# Authentication pages UI audit

**Source scope:** `frontend/auth/` (login, registration, OAuth callback, 2FA and device trust pages).  
**Current flow:** Authentication pages submit credential/provider actions to backend auth endpoints and route based on returned identity/session state. Verify each page's exact redirect and token-storage behavior against its script and auth API.  
**Tests:** See core `auth` audit and frontend tests; the browser E2E suite's package-resolution issue is tracked in [platform readiness](../platform-readiness.md).

```mermaid
flowchart LR
    Person[Candidate / employer / operator] --> Page[Login, registration or recovery]
    Page --> Client[Auth page scripts and API calls]
    Client --> Backend[Auth API and OAuth callbacks]
    Backend --> Token[Token/session response]
    Token --> Route[Role-aware next route]
```

## Improved target flow

```mermaid
flowchart LR
    Person[User] --> Page[Accessible auth page]
    Page --> Abuse[Rate limit, safe errors and abuse controls]
    Abuse --> Backend[Credential / OAuth state+PKCE / MFA validation]
    Backend --> Session[Rotating revocable session]
    Session --> Route[Allowlisted deep link with current role]
    Session --> Audit[Security audit and anomaly signal]
    Audit --> Operator[Alert and recovery runbook]
```

## Audit and implementation checklist

- Verify password, OTP, OAuth, MFA, recovery, logout, expiry, refresh and role-change behavior on each page.
- Prevent account enumeration, open redirects, token leakage in URL/referrer/logs, unsafe local storage, and OAuth state/PKCE bypass.
- Ensure forms have labels, autocomplete semantics, keyboard operation, focus/errors announced to assistive tech, and mobile/reflow support.
- Show safe pending/success/failure states and provide retry/help without duplicating account mutations.
- Confirm production origin/CSP/cookie/session settings and no developer-only OAuth or localhost defaults.
