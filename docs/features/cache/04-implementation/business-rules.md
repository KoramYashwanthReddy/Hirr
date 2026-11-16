# cache business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java:L24 @PreAuthorize("hasRole('SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/cache/distributed/enums/CacheWorkloadType.java
- src/main/java/com/hyrrapp/modules/cache/distributed/enums/InvalidationStatus.java

Transitions require method-level verification.
