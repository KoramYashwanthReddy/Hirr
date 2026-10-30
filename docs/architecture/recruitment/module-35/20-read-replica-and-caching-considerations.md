# Read-Replica and Caching Considerations

## 1. Read-Replica Routing

For ultra-high-volume multi-tenant deployments:
- Analytical read endpoints (`/api/v1/recruitment/analytics/**`) can be directed to PostgreSQL streaming read replicas.
- Transactional mutations (`RecruitmentAnalyticsProjectionConsumer` and outbox processing) remain on the write primary.
- Streaming replication lag of $< 100\text{ ms}$ is acceptable for analytical reporting windows.

## 2. In-Memory Caching Strategy

- Short-lived Redis caching (TTL: 60 to 300 seconds) can be placed in front of static historical windows (e.g. completed quarters or months).
- Intra-day current-date queries bypass cache or utilize cache invalidation upon incoming projection events.
- Client-side cache headers (`Cache-Control: private, max-age=60`) reduce repetitive HTTP polling.

