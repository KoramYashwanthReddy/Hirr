# Module 123 Implementation Map

- Module 123: Secrets Management, Credential Rotation, and Production Configuration Security
- Invariants: `INV-SEC-01` through `INV-SEC-08`.
- Dual-Key Overlap Policy: active credentials transition through `ACTIVE`, `RETIRING`, `RETIRED`, and `REVOKED` states with a bounded overlap window.
- Secret handling: plaintext values are not persisted; previews and audit entries are masked.
- Auditor Zero-Mutation Guard: support auditors may inspect evidence but cannot rotate or retire credentials.
- Runtime boundary: production configuration is validated by `ConfigurationSafetyValidator` before startup.
- Verification: `frontend/tests/module123-secrets-management.test.mjs`; external vault and rotation-drill verification remain required.
