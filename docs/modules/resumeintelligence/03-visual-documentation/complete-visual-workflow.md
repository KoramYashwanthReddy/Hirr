# resumeintelligence request flow

Generic Spring request structure; business behavior is method-specific and not inferred.

```mermaid
flowchart TD
 A[Browser or API caller] --> B[Spring security chain]
 B --> C[9 controller files]
 C --> D[25 service-named files; call unverified]
 D --> E[28 repository-named files; call unverified]
 E --> F[Configured PostgreSQL if used]
 C --> G[HTTP response or exception]
```
