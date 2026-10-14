# Module 14 — Identity, Authentication and SSO

## Implemented support

- OIDC Authorization Code flow with PKCE, state, nonce, discovery metadata, JWKS signature validation, issuer, audience, expiry, and redirect URI checks.
- Configurable company-scoped OIDC connections. The current provider model supports one connection per company.
- Existing HirrApp JWTs remain the application session token; password login and the existing fixed Google/Microsoft OAuth endpoints remain available.
- External identities are keyed by `OIDC + issuer + subject`. Email matching alone never links an account.
- Linking requires an authenticated HirrApp session. Unlinking is ownership-checked and refuses an account with no usable password.
- Client secrets are encrypted with the existing AES-GCM vault crypto and are never returned by APIs.
- Configuration changes and link/unlink operations use the existing audit service.

## Deliberate limitations

SAML 2.0 is unsupported and disabled. The repository has no SAML Service Provider dependency, metadata/certificate lifecycle, assertion replay store, or Spring Security SAML filter integration. A configuration screen without those controls would be unsafe, so SAML must not be enabled by configuration alone.

Just-in-time provisioning is disabled. The existing invitation and company-membership workflows must be extended before an external claim can safely create a member. An unmapped OIDC identity is rejected with instructions to sign in and link it.

Business integrations, calendar OAuth, login identities, and linked identities remain separate capabilities.

## Provider setup

Use `PUT /api/v1/identity/providers` as a company owner/admin (or platform admin):

```json
{
  "companyId": 123,
  "displayName": "Acme Entra ID",
  "issuer": "https://login.microsoftonline.com/<tenant-id>/v2.0",
  "clientId": "<client-id>",
  "clientSecret": "<entered-once-over-TLS>",
  "redirectUri": "https://app.example.com/api/v1/identity/providers/<id>/callback",
  "enabled": true,
  "allowAccountLinking": true,
  "allowJustInTimeProvisioning": false,
  "allowedEmailDomains": "acme.example"
}
```

Register the exact redirect URI with the provider. Required scopes are `openid profile email`; the provider must return a signed ID token and a trusted discovery document. Do not put secrets in source control or frontend storage. OIDC callback responses mint a HirrApp bearer JWT; raw provider tokens are not returned.

## Verification

The project Maven wrapper is currently not executable in the checked-in PowerShell environment because its Maven-home null-array check fails before Maven starts. Run `mvnw.cmd -DskipTests compile` in a normal Maven-enabled environment, then execute the backend test suite. No real provider connection was claimed or performed in this change.
