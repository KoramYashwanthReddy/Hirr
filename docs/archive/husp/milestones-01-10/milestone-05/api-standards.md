# MODULE 05: SEARCH API STANDARDS AND ARCHITECTURAL PRINCIPLES

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Executive Summary

This specification establishes the canonical REST API design standards, architectural invariants, routing taxonomy, and cross-cutting implementation conventions for the Hirr Unified Search Platform (HUSP). 

Every search endpoint, query parser, pagination evaluator, response envelope, and error structure across all future 60 modules must strictly conform to these standards to guarantee security by default, bounded resource consumption, backward compatibility, and clean separation between transport representations and persistent storage.

---

## 2. Core API Design Principles

1. **Consistent REST-Oriented Resource Naming**: All public endpoints follow pluralized nouns and canonical URI paths under `/api/v1/search/*`. Internal administrative and inter-service endpoints reside under `/internal/v1/search/*`.
2. **Explicit Contracts**: All request and response models are statically typed Data Transfer Objects (DTOs). Complete JPA entities and internal OpenSearch JSON documents must never be leaked directly across API boundaries.
3. **Strict Input Validation**: All incoming query terms, pagination bounds, facet selections, and sort parameters are validated on the server. Clients may never submit arbitrary OpenSearch Query DSL or unrestricted index targets.
4. **Stable Error Semantics**: Unambiguous HTTP status codes coupled with stable application error codes (`ErrorCode`) and safe messages using the standardized `ApiResponse<T>` envelope.
5. **Secure-by-Default & Server-Side Authorization**: All access decisions, domain filtering (e.g. candidates vs jobs), and visibility checks are enforced by Spring Security and domain filters on the backend. Frontend role checks are treated as display conveniences only.
6. **Explicit Tenant Isolation**: Company and candidate multi-tenancy is verified via authenticated `SearchPrincipal.getCompanyId()`. Client-supplied tenant IDs in query parameters are strictly validated against the server-derived identity.
7. **Bounded Resource Consumption**: Maximum page sizes are strictly capped (`max-page-size: 50`, `default-page-size: 20`). Query strings are length-limited (maximum 200 characters) to prevent regular expression or wildcard denial-of-service (ReDoS).
8. **Stateless Transport & Correlation**: Every request carries an `X-Correlation-ID` header (or W3C `traceparent`) propagated through MDC to link frontend interactions, API Gateway logs, search service executions, and Kafka events.

---

## 3. Search API Routing Taxonomy

```
/api/v1/search
├── GET /                                (Global Unified Multi-Domain Search)
├── GET /jobs                            (Specialized Job Search with Facets)
├── GET /companies                       (Verified Employer Directory Search)
├── GET /candidates                      (Role-Gated Candidate Search [Recruiters/Admins Only])
├── GET /facets                          (Dynamic Aggregation Bucket Counts)
├── GET /suggestions                     (Fast Prefix Typeahead & Query Autocomplete)
├── GET /recent                          (Authenticated User Search History)
├── POST /recent                         (Save Search Query to History)
└── DELETE /recent                       (Clear Authenticated User Search History)

/internal/v1/search                      (Inter-Service & Gateway Access Only - Requires X-Internal-Service-Key)
├── POST /reindex                        (Trigger Bulk Background Projection Reindexing)
├── POST /index/job                      (Synchronous Job Projection Ingestion)
├── DELETE /index/job/{jobId}            (Evict Job Projection from Search)
├── POST /index/company                  (Synchronous Company Projection Ingestion)
├── DELETE /index/company/{companyId}    (Evict Company Projection from Search)
├── POST /index/candidate                (Synchronous Candidate Projection Ingestion)
├── DELETE /index/candidate/{candidateId}(Evict Candidate Projection from Search)
└── POST /events                         (Idempotent Search Inbox Event Ingestion)
```

---

## 4. Ingress & Gateway Alignment

All incoming external traffic enters via `hyrrapp-gateway` (Port 8080) and routes to `hyrrapp-search-service` (Port 8088):
- Edge Gateway validates incoming JWT tokens, injects downstream tracing headers (`traceparent`, `X-Correlation-ID`), and proxies to `http://hyrrapp-search-service:8088`.
- Direct public access to port 8088 is blocked at the network firewall / VPC boundary.

