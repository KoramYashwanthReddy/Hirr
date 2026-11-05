# HUSP Module 81: Pagination and Enrichment Optimization

## 1. Deep Pagination Optimization (Keyset vs Offset)

* **Offset Pagination Bottleneck**: Traditional `OFFSET N LIMIT M` in SQL forces PostgreSQL to scan and discard $N$ rows before returning $M$ records. For page numbers $> 20$ (e.g. offset 1000), query time increases linearly.
* **Keyset / Seek Pagination Strategy**: For deep pagination, queries utilize seek anchors (`WHERE (score, created_at, id) < (:lastScore, :lastCreatedAt, :lastId) ORDER BY score DESC, created_at DESC, id DESC LIMIT :pageSize`), maintaining $O(1)$ index lookup latency regardless of page depth.
* **Clamping Maximum Window**: HUSP limits maximum window depth to 10,000 records. Requests beyond this boundary prompt the user to refine filter criteria.

## 2. In-Memory Entity Enrichment Batching

In recruitment search results, candidate entities must be enriched with:
* Bio, headlines, and avatar URLs (`UserProfile`)
* Candidate visibility and privacy flags (`UserProfilePrivacy`)
* Skills, experience levels, and certifications

Rather than fetching related entities sequentially within mapping loops, Module 81 enforces batch loading:
```java
// 1. Collect all entity IDs from current page (e.g., 20 candidate IDs)
Set<UUID> userIds = results.stream().map(CandidateDocument::getUserId).collect(Collectors.toSet());

// 2. Single batch SQL query with IN clause
Map<UUID, UserProfile> profileMap = userProfileRepository.findByUserIdIn(userIds)
        .stream().collect(Collectors.toMap(UserProfile::getUserId, p -> p, (a, b) -> a));

// 3. O(1) in-memory lookup during DTO assembly
UserProfile profile = profileMap.get(candidate.getUserId());
```
This reduces database round-trips from $O(N)$ to $O(1)$ per enrichment category.

