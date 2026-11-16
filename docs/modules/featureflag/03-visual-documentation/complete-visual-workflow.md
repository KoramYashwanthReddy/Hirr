# featureflag request flow

Generic Spring request structure; business behavior is method-specific and not inferred.

```mermaid
flowchart TD
 A[Browser or API caller] --> B[Spring security chain]
 B --> C[13 controller files]
 C --> D[13 service-named files; call unverified]
 D --> E[15 repository-named files; call unverified]
 E --> F[Configured PostgreSQL if used]
 C --> G[HTTP response or exception]
```
