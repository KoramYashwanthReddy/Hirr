# Module 23 — Deduplication Strategy

**Project:** HirrApp — Hirr Unified Search Platform (HUSP)  
**Module:** 23 of 60  
**Phase:** 4 — Query Processing and Search Experience  
**Date:** 2026-11-01  

---

## 1. Identity-Based Deduplication Rules

`UniversalResultBlender.deduplicateAndBlend(...)` deduplicates strictly on the canonical composite identifier:

```
canonicalId = "<entityType>:<entityId>"
```

### Key Guarantees
1. **Same Domain + Same Entity ID (`job:501` and `job:501`):** Collapsed into a single `UniversalSearchHitDto`, retaining the entry with the better (lower) `domainRank` or higher `rawScore`.
2. **Same Domain + Distinct Entity IDs with Identical Titles (`job:10` titled `"Software Engineer"` and `job:11` titled `"Software Engineer"`):** **Never collapsed.** Distinct job postings, candidates, or documents that share a title or name are distinct business records and are preserved in full.
3. **Different Domains + Identical Numeric Entity ID (`job:10` and `company:10`):** **Never collapsed.** Because the composite key includes the entity type prefix (`job:10` vs `company:10`), cross-domain numeric ID collisions are impossible.

