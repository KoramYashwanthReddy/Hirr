# Event Schema Compatibility Policy

### 1. Permitted Additive Changes (Backward Compatible)
The following modifications are fully permitted within the same major schema version:
1. Adding new optional fields to the payload class.
2. Adding new fields with sensible default values.
3. Adding new metadata key-value pairs to `metadata`.
4. Adding new consumer services to an existing event stream without impacting other consumers.

### 2. Forbidden Breaking Changes (Major Version Increment Required)
The following modifications break consumer compatibility and are blocked by `EventSchemaValidator`:
1. Renaming an existing field.
2. Removing an existing field still relied upon by any registered consumer.
3. Changing the data type of an existing field (e.g., Long -> String, Long -> Object).
4. Changing field nullability from optional to mandatory.
5. Emitting raw passwords, hashes, tokens, or payment card numbers (blocked by sensitive data filter).
6. Changing the aggregate message key pattern, which would violate Kafka partition ordering.

### 3. Verification Enforcement
All payload classes must be annotated with:
* `@JsonIgnoreProperties(ignoreUnknown = true)`
* `@JsonInclude(JsonInclude.Include.NON_NULL)`\n