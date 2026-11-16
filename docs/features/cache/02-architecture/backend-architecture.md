# cache backend architecture

Controllers:

- src/main/java/com/hyrrapp/modules/cache/distributed/controller/SuperAdminDistributedCacheController.java

Services:

- src/main/java/com/hyrrapp/modules/cache/distributed/service/CrossServiceCacheInvalidationService.java
- src/main/java/com/hyrrapp/modules/cache/distributed/service/DistributedCacheManagerService.java
- src/main/java/com/hyrrapp/modules/cache/distributed/service/DistributedCachePolicyService.java

Repositories:

- src/main/java/com/hyrrapp/modules/cache/distributed/repository/DistributedCacheInvalidationEventRepository.java
- src/main/java/com/hyrrapp/modules/cache/distributed/repository/DistributedCachePolicyRepository.java

Names do not prove call relationships.
