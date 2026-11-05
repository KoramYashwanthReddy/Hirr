# PROFILE SERVICE MIGRATION & CUTOVER STRATEGY

---

## 1. Phased Migration Stages

- **Stage A (Coexistence):**
  - Profile Service deployed on port `8085`.
  - Gateway routes internal calls `/internal/v1/profile/**` to Profile Service.
  - Gateway routes `/api/v1/profile-service/**` to Profile Service.
  - Baseline monolith `/api/profile/**` routes remain operational to protect existing clients.
- **Stage B (Dual Read & Verification):**
  - Verify data parity between monolith `user_profiles` and Profile Service.
- **Stage C (Gateway Route Cutover):**
  - Repoint `/api/profile/**` and `/api/v1/profile/**` directly to `hyrrapp-profile-service`.
- **Stage D (Monolith Decommission):**
  - Remove monolith profile controller and repositories.

---

## 2. Database Safety Confirmation

PostgreSQL port 5432 was NOT contacted during testing or execution. Isolated H2 in-memory databases were utilized.\n