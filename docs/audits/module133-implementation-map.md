# Module 133 Implementation Map: Enterprise Single Sign-On, Identity Federation & Automated User Provisioning

## 1. Architectural Baseline & Existing Assets Discovered
- **System:** HirrApp Ultimate Enterprise Support Platform
- **Phase:** Phase 29 — *Enterprise Identity Federation, Single Sign-On & Directory Synchronization*
- **Module:** 133 of 135
- **Existing Authentication Architecture:**
  - `User.java` in `com.hyrrapp.modules.auth.entity` with `password`, `email`, `role`, `active`, and `twoFactorEnabled`.
  - `ExternalIdentity.java` and `OAuthProvider.java` in `com.hyrrapp.modules.auth.entity` used for consumer social login (Google, Microsoft).
  - Spring Security with JWT token issuance (`JwtTokenProvider.java`), stateless sessions, and custom filters in `SecurityConfig.java`.
  - `spring-security-oauth2-jose` dependency present in `pom.xml` providing Nimbus JOSE/JWT verification capabilities.
  - Multi-tenant company isolation governed by `Company.java`, `CompanyMember.java`, `CompanyRole.java`, and `CompanySecurityEvaluator.java`.
- **Selected Identity Standards:**
  - **OpenID Connect (OIDC) & OAuth 2.0 Authorization Code with PKCE (`S256`)**: Provides industry-standard corporate identity federation for enterprise IDPs (Okta, Microsoft Entra ID, Google Workspace, Generic OIDC).
  - **SCIM 2.0 (System for Cross-domain Identity Management)**: Standards-compliant automated directory provisioning (`/api/v1/scim/v2/Users` and `/api/v1/scim/v2/ServiceProviderConfig`) supporting user creation, attribute synchronization, and safe deactivation without hard deletions.
  - *SAML 2.0 Assessment*: Evaluated and deemed unsupported for Module 133 to prevent introducing heavyweight XML parsing risks (XML Signature Wrapping / XXE) without native Spring Security SAML dependencies. OIDC is the preferred enterprise modern standard.

## 2. Invariants Governance (INV-SSO-01 to INV-SSO-08)
- `INV-SSO-01`: Company-Scoped Identity Federation & Domain Association
- `INV-SSO-02`: Cryptographic OIDC State & PKCE Nonce Verification (10-minute TTL, single-use)
- `INV-SSO-03`: Strict Token & Claim Validation via Standard JOSE / OIDC (RS256/ES256, issuer, audience, exp, nonce)
- `INV-SSO-04`: Stable Federated Identity Key `(issuer, external_subject, company_id)` & Safe Account Linking
- `INV-SSO-05`: Non-Privilege Escalation & Default Authorization Boundary (No automatic `SUPER_ADMIN`/`ADMIN` grants)
- `INV-SSO-06`: Configurable Company SSO Enforcement (`OPTIONAL`, `REQUIRED_FOR_MEMBERS`, `DISABLED`) & Break-Glass Recovery
- `INV-SSO-07`: SCIM 2.0 Directory Synchronization & Idempotent Provisioning
- `INV-SSO-08`: Auditor Zero-Mutation Guard & Cryptographic Audit Ledger (`app_sso_audit_ledger` with SHA-256 event hashes)

## 3. Relational Schema Architecture (`app_sso_*`)
- `app_sso_configurations`: Tenant-scoped IDP settings, endpoints, domain association, enforcement mode, and validation status.
- `app_sso_auth_transactions`: Short-lived OIDC authorization transactions with `state`, `nonce`, `code_verifier`, and `expires_at`.
- `app_sso_federated_identities`: Stable bindings between external IDP subjects and internal HirrApp `User` records.
- `app_sso_role_mappings`: Explicit group-to-company-role mappings preventing unauthorized privilege elevation.
- `app_sso_scim_credentials`: Hashed SCIM 2.0 enterprise bearer credentials with rotation and revocation support.
- `app_sso_audit_ledger`: Immutable cryptographic ledger recording all IAM, configuration, linking, and provisioning events.

## 4. Frontend IAM / SRE Console
- Path: `frontend/app/support-sso/`
- Semantic HTML5 structure with 5 ARIA tabpanels: Overview, Identity Providers, Role Mappings, SCIM Provisioning, Audit Ledger.
- Responsive design, WCAG 2.2 AA compliant keyboard navigation and contrast ratios.
- Sensitive credential masking with single-view rotation modals.

