# HirrApp Microservices Testing Golden Path Standard

## 1. Multi-Tier Testing Pyramid

The testing strategy follows a standard testing pyramid to ensure fast feedback and high confidence:

```
         / \
        / E2E \       <- Module 39 End-to-End Integration
       /-------\
      / Contract\     <- Module 41 API & Event Compatibility
     /-----------\
    / Integration \   <- MockMvc Controller, JPA Slice, Security Slice
   /---------------\
  /   Unit Tests    \ <- Fast, in-memory, deterministic domain tests
 /-------------------\
```

---

## 2. Test Layer Standards

### 2.1 Unit Tests
- Fast, zero external network calls, no Spring context needed.
- Test pure domain logic, mathematical models, formatting, and DTO mapping.
- Example: `LibrarySampleUtilTest.java`.

### 2.2 Integration Tests (MockMvc & Security Slice)
- Uses `@SpringBootTest` with `@ActiveProfiles("test")`.
- Bootstraps the WebApplicationContext with `SecurityMockMvcConfigurers.springSecurity()`.
- Validates:
  - 401 Unauthorized for unauthenticated requests.
  - 403 Forbidden for insufficient roles.
  - 201 Created and 200 OK for valid authenticated requests.
  - 400 Bad Request with field error maps for invalid inputs (`@Valid`).
  - Tenant data segregation (Tenant A cannot see Tenant B's data).
- Example: `TemplateControllerIntegrationTest.java`.

---

## 3. Test Isolation & Safety Constraints

1. **No Production Database Connections**:
   Tests must use in-memory H2 databases (`jdbc:h2:mem:...`) or ephemeral test containers.
2. **PostgreSQL Port 5432 Protection**:
   Tests must never issue `DROP DATABASE`, `TRUNCATE`, or destructive schema modifications on port 5432.
3. **Redis Protection**:
   Tests must never execute Redis `FLUSHALL` or `FLUSHDB`.
4. **Mock External Providers**:
   Tests must mock external email providers (SendGrid, Mailgun), payment gateways (Stripe), and push notification brokers (FCM/VAPID).

