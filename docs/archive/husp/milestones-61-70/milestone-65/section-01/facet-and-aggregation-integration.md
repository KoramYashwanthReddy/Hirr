# Module 65 — Facet and Aggregation Integration

## 1. Facet Aggregation Reuse
Module 65 integrates directly with the canonical faceted search system established in Module 22 (`SearchService.getFacets`).

## 2. Dynamic Facet Endpoint
Endpoint: `POST /api/v1/search/filters/facets`
Returns structured aggregation buckets grouped by filter dimension:
- `workMode`: e.g., Remote (45), Hybrid (30), On-site (15)
- `employmentType`: e.g., Full-time (60), Contract (20)
- `experienceLevel`: e.g., Entry (10), Mid (35), Senior (40), Lead (15)
- `location`: e.g., Hyderabad (50), Bengaluru (45)
- `department`: e.g., Engineering (55), Product (20)
- `company`: e.g., Google (12), Acme Corp (8)

## 3. Multi-Tenant Aggregation Isolation
All aggregation counts are strictly isolated to the caller's authorized tenant context. A recruiter in Tenant A will never observe facet bucket counts containing requisitions or candidates belonging to Tenant B.

