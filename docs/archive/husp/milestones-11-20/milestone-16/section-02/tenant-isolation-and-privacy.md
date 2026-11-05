# Module 16 — Tenant Isolation and Privacy

**Platform:** Hirr Unified Search Platform (HUSP)  
**Module:** 16 — Index Reconciliation, Replay, and Recovery  
**Phase:** 3 — Data Ingestion and Index Synchronization  

---

## 1. Multi-Tenant Scoping

HirrApp is a multi-tenant platform. Reconciliation operations must strictly honor tenant boundaries:

1. **Targeted Tenant Reconciliation:**
   - `ReconciliationBatchRequest` allows passing `tenantId`.
   - When `tenantId` is specified, documents outside the target tenant's scope are ignored during batch evaluation.

2. **Cross-Tenant Leakage Prevention:**
   - Extractor mapping and repair actions tag every document envelope with the appropriate `companyId` (tenant ID).
   - Ineligible document deletion evaluates tenant ownership before issuing delete requests to write aliases.

3. **Audit Trail Data Minimization:**
   - Audit records in `DiscrepancyItem` log only system metadata: document IDs, entity types, source primary keys, discrepancy categories, and diagnostic reasoning.
   - PII, candidate passwords, contact details, or sensitive resume contents are **never recorded** in audit logs or checkpoint tables.

