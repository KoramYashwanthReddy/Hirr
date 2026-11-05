# Search API Security Audit

## 1. Search API Threat Model
Search APIs are vulnerable to specialized denial-of-service, resource exhaustion, and injection vectors:
1. **Unbounded Pagination (Deep Paging DoS)**: Attackers request `page=100000&size=1000`, causing massive memory pressure and CPU thrashing in Lucene/OpenSearch.
2. **Wildcard / Regular Expression Explosions**: Unchecked queries with leading wildcards (`*a*b*c*`) or nested regex can exhaust search node thread pools.
3. **Query Length Floods**: Multi-megabyte HTTP payload bodies or URL parameters designed to buffer overflow parser logic.
4. **Lucene Syntax Injection**: Malicious boolean operators or unescaped characters (`:`, `~`, `^`, `AND`, `NOT`) altering query intent or traversing hidden indices.

## 2. API Protection Implementation & Defense In Depth
* **Pagination Clamping**: `maxPageSize` is strictly bounded to 100 items per page; requests exceeding 100 are clamped automatically. Maximum `from + size` is bounded to 10,000.
* **Query Length Limits**: Search query strings are truncated or rejected if exceeding 256 characters (configurable up to 500 characters).
* **Lucene Syntax Escaping**: User queries pass through `QueryParsers.escape` or use structured `MultiMatchQueryBuilder` / `DisMaxQueryBuilder` where user input is treated strictly as text tokens rather than executable query syntax.
* **Rate Limiting & Actuator Isolation**: Search endpoints are subject to IP and tenant rate limits; actuator and debug endpoints are bound to internal networks and protected by administrative roles.

## 3. Verification Matrix
| Threat Vector | Defense Mechanism | Audit Outcome | Evidence |
| :--- | :--- | :--- | :--- |
| **Deep Pagination Flood** | Clamped to `maxPageSize=100` and `window<=10000` | VERIFIED | `TC-58-07` |
| **Excessive Query Length** | Truncated / bounded at length threshold | VERIFIED | `TC-58-07` |
| **Lucene Operator Injection** | Tokenized via match query builders without raw query string parsing | VERIFIED | `TC-58-08` |
| **Unauthenticated API Access** | Spring Security filter chain 401 response | VERIFIED | `TC-58-01` |

