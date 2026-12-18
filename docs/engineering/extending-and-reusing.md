# Extending & Reusing HirrApp Components

HirrApp includes several modular, high-leverage capabilities that external Java/Spring Boot teams can study or reuse:

1. **Outbound SSRF & Webhook Guard (`OutboundNetworkSecurityService` + `WebhookDestinationValidator` + `WebhookSignature`):**
   - Source: `src/main/java/com/hyrrapp/modules/integration/resilience/OutboundNetworkSecurityService.java`
   - Standalone open-source extraction: `egress-guard` (zero-dependency Java 21 core + Spring Boot starter).
2. **Tenant-Scoped Authority Isolation (`TenantContextFilter` + `TenantAuthorizationService`):**
   - Source: `src/main/java/com/hyrrapp/common/tenant/`
   - Pattern: Strips cross-company authorities per request and resolves `CompanyRole` strictly from verified active `company_members` rows for `X-Company-ID`.
3. **Restricted Polymorphic Redis Serialization (`RedisObjectMapperFactory`):**
   - Source: `src/main/java/com/hyrrapp/config/redis/RedisObjectMapperFactory.java`
   - Pattern: Explicit `BasicPolymorphicTypeValidator` allowlist preventing arbitrary gadget deserialization in generic Redis caches.
4. **Repository Structure & Secret Hygiene Scanners (`scripts/audit/`):**
   - `scripts/audit/scan_secrets.py`, `scripts/audit/validate-structure.py`, `scripts/audit/validate-docs.ps1`.
