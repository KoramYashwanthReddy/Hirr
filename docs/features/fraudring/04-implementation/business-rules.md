# fraudring business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/fraudring/controller/FraudRingController.java:L24 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/fraudring/model/AnalysisRunStatus.java
- src/main/java/com/hyrrapp/modules/fraudring/model/ClusterStatus.java
- src/main/java/com/hyrrapp/modules/fraudring/model/EntityType.java
- src/main/java/com/hyrrapp/modules/fraudring/model/RelationshipType.java

Transitions require method-level verification.
