# MODULE 05: TESTING STANDARDS AND QUALITY GATES

**Platform**: Hirr Unified Search Platform (HUSP)  
**Parent System**: HirrApp Enterprise Recruitment Platform  
**Component**: Module 05 — Search API Standards and Implementation Conventions  
**Status**: APPROVED & VALIDATED  
**Date**: November 2026  

---

## 1. Testing Pyramid for Search Subsystems

Every search module in HUSP must implement automated tests at three distinct levels:

```
         / \
        /   \      E2E & MockMvc Integration Tests (20%)
       /-----\     - Endpoint contracts, JWT auth, tenant isolation
      /       \    
     /---------\   Search Engine & Scorer Unit Tests (30%)
    /           \  - Query parser, filter matching, scoring weights
   /-------------\ Architectural & Safety Invariant Tests (50%)
                   - Port 5432 protection, zero cross-service joins
```

---

## 2. Quality Gate Rules

1. **Zero Port 5432 References**: Verified by `SearchServiceArchitectureTest.java` before every commit.
2. **Zero Cross-Service JPA Joins**: Entities in `com.hyrrapp.search.model` must never declare `@ManyToOne` or `@OneToMany` targeting foreign tables.
3. **MockMvc API Contract Verification**:
   - Status code assertions: `status().isOk()`, `status().isForbidden()`, `status().isBadRequest()`.
   - Response envelope assertions: `jsonPath("$.success").value(true)`, `jsonPath("$.code").value("SUCCESS")`.
4. **Zero-Dependency Execution**: All tests must run cleanly without external Docker containers via in-memory H2.
5. **Execution Command**:
   ```powershell
   .\mvnw.cmd test -f services\hyrrapp-search-service\pom.xml
   ```

