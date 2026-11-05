# Hirr Unified Search Platform (HUSP) — Module 49: Test Environment and Execution Reproducibility Guide

## 1. Prerequisites and Environment Setup

### 1.1 Toolchains
- **JDK**: Java 21 LTS (Oracle OpenJDK 21 or Eclipse Temurin 21)
- **Build Tool**: Apache Maven 3.9+ (via bundled `mvnw.cmd` / `./mvnw`)
- **Node.js**: v18.x or v20.x LTS with npm 9+
- **Operating System**: Windows / Linux / macOS

### 1.2 Configuration Profiles
- The test suite executes under the `@ActiveProfiles("test")` profile.
- In-memory H2 database is configured for fast, isolated repository verification (`jdbc:h2:mem:search_test_db`).
- Embedded test OpenSearch mocks and test Redis instances operate in non-blocking test modes.

---

## 2. Step-by-Step Reproduction Commands

### 2.1 Executing Module 49 End-to-End Suite
To run the dedicated 19 integration tests for Module 49:
```powershell
.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service -Dtest=SearchEndToEndIntegrationAndCrossRoleTest
```
**Expected Outcome**: `Tests run: 19, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.

### 2.2 Executing Full Backend Search Service Suite
To run all 712 automated tests in `hyrrapp-search-service`:
```powershell
.\mvnw.cmd test -f services/pom.xml -pl hyrrapp-search-service
```
**Expected Outcome**: `Tests run: 712, Failures: 0, Errors: 0, Skipped: 0`, `BUILD SUCCESS`.

### 2.3 Executing Frontend Test Suite
To run all 752 automated tests in the frontend workspace:
```powershell
npm test --prefix frontend -- --watchAll=false
```
**Expected Outcome**: `pass 752`, `fail 0`, `duration_ms ~6000ms`.

---

## 3. Deterministic Verification Invariants
1. **Zero Flakiness**: All tests avoid non-deterministic sleeps; timeouts are bounded and clock-mocked.
2. **Hermetic State**: Each `@Nested` test class uses `@BeforeEach` to clean up mock contexts and reset security contexts.
3. **Strict Isolation**: No shared mutable static state exists across test executions.

