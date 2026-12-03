# Module 122 Implementation Map

- Module 122: Advanced Identity Security and Privileged Access
- Phase: 25
- Architecture: modular monolith with Spring Security and stateless JWT sessions.
- Privileged operations: administrator role assignment, account suspension, and security configuration changes.
- Controls: strict least privilege, anti-escalation checks, step-up authentication, credential-version invalidation, and refresh-token revocation.
- Auditor Zero-Mutation Guard: `ROLE_SUPPORT_AUDITOR` and quality-auditor roles cannot perform mutations.
- Verification: `frontend/tests/module122-identity-security.test.mjs` and `src/test/java/com/hyrrapp/common/iam/Module122IdentitySecurityTest.java`.
