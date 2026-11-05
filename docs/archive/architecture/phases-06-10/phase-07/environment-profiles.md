# Module 07: Environment Profiles & Startup Safety Validation

## 1. Executive Summary

This document specifies the environment profile architecture and startup validation invariants enforced across the **HirrApp recruitment platform**.

To prevent dangerous configuration drift—such as accidental execution against a production database from a local machine, or starting a production cluster with placeholder credentials from `.env.example`—HirrApp implements strict profile boundaries. In particular, [`ConfigurationSafetyValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/ConfigurationSafetyValidator.java) executes during Spring Boot application startup, enforcing fail-closed assertions on security, database, and token settings before HTTP traffic is accepted.

---

## 2. Spring Profiles Matrix

| Profile Name | Target Environment | Database Source | Redis Mode | DDL Auto | SQL Init | Actuator Exposure |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| **`default` / none** | Local Workstation | PostgreSQL on `localhost:5432` | In-memory fallback (`enabled=false`) | `validate` | `always` | `health,info,metrics` |
| **`dev`** | Local Developer Debug | PostgreSQL on `localhost:5432` | In-memory fallback (`enabled=false`) | `validate` | `never` | `health,info,metrics` |
| **`test`** | Automated Unit / Integration Tests | In-Memory H2 (`jdbc:h2:mem:...`) | Disabled | `validate` | `always` (`schema.sql`) | Minimal |
| **`staging`** | Staging / Pre-Production Cluster | Cloud PostgreSQL (`hyrrapp_staging`) | Managed Redis Cluster (`enabled=true`) | `validate` | `never` | `when_authorized` (Admin) |
| **`prod`** | Production Cluster | Cloud PostgreSQL (`hyrrapp`) | Managed Redis Cluster (`enabled=true`) | `validate` | `never` | `when_authorized` (Admin) |

---

## 3. Profile-Specific Invariants & Configuration Behaviors

### 3.1 Local Development Profile (`dev`)
- **File**: [`src/main/resources/application-dev.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/application-dev.yaml)
- **Ergonomics**: Designed for lightweight startup without requiring external Redis instances (`app.redis.enabled: false`, `cache.type: none`).
- **Logging**: Detailed debugging enabled for application packages (`com.hyrrapp: DEBUG`), standard logging for root.
- **Safety**: `spring.jpa.hibernate.ddl-auto: validate` ensures developer code does not alter schema tables directly.

### 3.2 Automated Testing Profile (`test`)
- **File**: [`src/test/resources/application.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/resources/application.yaml)
- **Isolation**: Strictly binds datasource to in-memory H2 database (`jdbc:h2:mem:hyrrapp_test;DB_CLOSE_DELAY=-1;MODE=PostgreSQL`).
- **Port 5432 Protection**: Zero connections are ever initiated to PostgreSQL on port 5432 during automated test execution.
- **Reproducibility**: `schema.sql` initializes complete schema deterministically on each test run.

### 3.3 Production Profile (`prod`)
- **File**: [`src/main/resources/application-prod.yaml`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/resources/application-prod.yaml)
- **Fail-Closed Secrets**: Mandatory environment variables `${JWT_SECRET}` and `${HYRRAPP_INTERNAL_SERVICE_KEY}` have **no fallback defaults**. If absent from the environment, startup halts immediately.
- **Database Safety**: `spring.jpa.hibernate.ddl-auto: validate` and `spring.sql.init.mode: never` guarantee that the application never executes DDL drops, alters, or schema scripts at runtime against the production database.
- **Actuator Lockdown**: Detailed health metrics are restricted to authenticated users holding `ROLE_ADMIN` or `ROLE_SUPER_ADMIN` (`show-details: when_authorized`).

---

## 4. Startup Safety Validation ([`ConfigurationSafetyValidator.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/config/ConfigurationSafetyValidator.java))

During Spring context initialization (`@PostConstruct`), `ConfigurationSafetyValidator` evaluates the active environment and halts execution with an `IllegalStateException` if dangerous conditions exist:

```java
@PostConstruct
public void validateConfigurationSafety() {
    if (isProductionEnvironment()) {
        validateProductionConfiguration();
    }
}
```

### Production Invariant Rules:
1. **Mandatory JWT Secret**: Rejects missing or blank `hyrrapp.jwt.secret`.
2. **Key Length Check**: JWT secret must be at least 256 bits (32 bytes). Shorter keys fail startup.
3. **Template Placeholder Rejection**: Rejects secrets matching `your_jwt_secret_min_64_hex_chars_here` or containing `CHANGE_ME_`.
4. **Prohibited Weak Secrets**: Rejects common weak values: `secret`, `password`, `admin`, `change-me`.
5. **No In-Memory DB in Prod**: Rejects JDBC URLs matching `jdbc:h2:mem:`.
6. **No Placeholder DB Password**: Rejects database passwords matching `your_database_password_here`.
7. **Service Authentication Key Check**: Rejects missing, placeholder, or short (< 32 chars) `hyrrapp.services.internal-service-key`.

---

## 5. Verification Test Evidence

All environment profile and safety validator assertions were verified by [`ConfigurationBaselineAndValidationTest.java`](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/test/java/com/hyrrapp/common/config/ConfigurationBaselineAndValidationTest.java) (19 tests, 0 failures):
- `testActiveEnvironmentSafety`: Confirmed that test profile passes cleanly.
- `testProductionRejectsPlaceholderJwtSecret`: Confirmed fail-closed on placeholder JWT secret.
- `testProductionRejectsShortJwtSecret`: Confirmed fail-closed on key < 32 bytes.
- `testProductionRejectsH2Datasource`: Confirmed fail-closed on in-memory database URL.
- `testProductionRejectsPlaceholderDbPassword`: Confirmed fail-closed on placeholder DB password.
- `testProductionAcceptsValidConfiguration`: Confirmed startup succeeds with valid production secrets.
- `testProductionRejectsPlaceholderInternalServiceKey`: Confirmed fail-closed on placeholder internal service key.
- `testProductionProfileIdentification`: Confirmed that `prod` and `production` profiles are accurately identified while `dev` and `test` are recognized as non-production.

