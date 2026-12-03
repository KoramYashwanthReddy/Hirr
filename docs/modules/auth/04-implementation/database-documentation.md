# auth data source evidence

- src/main/java/com/hyrrapp/modules/auth/entity/ExternalIdentity.java

Password recovery persistence is owned by the authentication implementation:

- Core Flyway migration: `src/main/resources/db/migration/V1_1__durable_password_reset_tokens.sql`.
- The reset table stores a unique token hash, user reference, expiry, consumed timestamp, and creation timestamp. It never stores the raw email-link token.
- `users.credential_version` is incremented after password reset and compared against the signed JWT claim on authenticated requests.
- The optional identity service owns the corresponding table in `services/hyrrapp-identity-service/src/main/resources/db/schema.sql`.

SQL filename candidates (9):

- No matching source evidence found by this inventory scan.

Name matches do not prove applicability or execution.
