# Module 33 — Gaps, Limitations, and Future Considerations

## 1. Known Scope Boundaries
In accordance with strict modularity guidelines, Module 33 delivers the backend search history, popular searches, and query suggestion engine. The following areas are intentionally reserved for subsequent modules:

1. **Frontend UI Rendering (Reserved for Module 34)**:
   - Module 33 provides REST APIs and JSON envelopes. Rendering the search dropdown, recent search chips, click-to-delete buttons, and keyboard navigation in the web client is assigned to **Module 34: Search Frontend, Results Pages, and Navigation**.
2. **Personalized Search Re-ranking (Reserved for Phase 7 Modules)**:
   - Recent search terms are currently surfaced in query suggestions and history listings. Utilizing a user's recent search terms to alter OpenSearch candidate retrieval rankings (e.g., query-intent personalization) belongs to personalization ranking stages.
3. **Distributed Redis Caching for Popular Searches**:
   - The current implementation queries indexed PostgreSQL relational tables directly with sub-millisecond execution times in local and test environments. In high-traffic multi-region production deployments, caching the popular search list in Redis with a 5-minute TTL can be layered in without altering the API contract.
4. **Asynchronous Popular Query Aggregation via Kafka**:
   - Query recording is executed transactionally during search submission. In ultra-high QPS scenarios, writing raw search events to Kafka and processing aggregates via an asynchronous stream processor (e.g., Flink or Kafka Streams) can decouple aggregation load from request latency.

## 2. Risk Assessment & Mitigation
| Risk | Potential Impact | Mitigation in Module 33 |
|---|---|---|
| **Privacy Leakage via Popular Queries** | An uncommon search by a single user could be exposed to other users. | Enforced strict `minUniqueUsers >= 2` threshold before any query is marked eligible. |
| **Storage Bloat from High-Frequency Searchers** | Excessive search history rows filling the database. | Bounded history (`maxEntriesPerUser = 20`) with instant oldest-entry eviction, plus retention pruning (`retentionDays = 30`). |
| **Object ID Enumeration & Unauthorized Deletion** | Malicious user attempting to delete another user's search history by guessing IDs. | Repository query requires compound match `findByIdAndUserId(id, userId)`. Missing or mismatched entries throw 404 (safe anti-enumeration). |
| **Spam / Query Injection** | Users attempting to game trending searches with bot scripts. | Multi-user thresholding (`uniqueUsersCount`) ensures one user/bot cannot trigger popular query exposure. |

