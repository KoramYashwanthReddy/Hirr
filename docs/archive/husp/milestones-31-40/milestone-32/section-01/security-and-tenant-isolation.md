# HUSP Module 32 — Security, Authorization, and Tenant Isolation

## 1. Domain-Level Access Control Rules
The Search Autocomplete Engine strictly prevents cross-domain visibility violations and leaks of restricted information:

| Domain | Access Policy | Anonymous Caller Behavior | Authenticated Candidate Behavior | Recruiter / Admin Behavior |
| :--- | :--- | :--- | :--- | :--- |
| **`job`** | Public (Active postings) | Included in results | Included in results | Included in results |
| **`company`** | Public (Verified organizations) | Included in results | Included in results | Included in results |
| **`candidate`** | Restricted (Recruiter / Admin only) | Multi-domain: Silently omitted.<br>Explicit filter: **403 ACCESS_DENIED**. | Multi-domain: Silently omitted.<br>Explicit filter: **403 ACCESS_DENIED**. | Included in results if `searchable == true`. |
| **`document`** | Tenant-Scoped (Internal docs) | Multi-domain: Silently omitted.<br>Explicit filter: **403 ACCESS_DENIED**. | Multi-domain: Silently omitted.<br>Explicit filter: **403 ACCESS_DENIED**. | Included **only** if document `companyId` matches caller's `effectiveTenantId`. |

## 2. PII Protection and DTO Sanitization
Autocomplete suggestions are returned as a minimal, projection-safe DTO (`AutocompleteSuggestionDto`).
- **No Private Contact Info:** Candidates' personal phone numbers, email addresses, physical street addresses, or full resume bodies are never projected or included in typeahead responses.
- **Searchable Flag Enforcement:** Candidates who have marked their profiles as non-public or non-searchable (`searchable == false` or `publicProfile == false`) are strictly excluded at query time.
- **No Sensitive Document Leakage:** Document suggestions expose only public metadata (`title`, `category`), preventing exposure of underlying content or attachments.

## 3. Strict Tenant Isolation
- For the `document` domain, the user's `effectiveTenantId` is derived exclusively from the verified server-side JWT `SearchPrincipal` (`principal.getCompanyId()`).
- Client-supplied tenant overrides are ignored.
- In OpenSearch queries, a mandatory filter clause `bool.filter(term("tenantId", effectiveTenantId))` is applied.
- In local fallback queries, an exact match `Objects.equals(effectiveTenantId, doc.getCompanyId())` is enforced before suggestions are materialized.

