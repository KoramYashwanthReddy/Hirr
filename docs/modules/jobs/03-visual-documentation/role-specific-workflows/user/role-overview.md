# USER — jobs

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L30 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L40 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L60 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L73 @PreAuthorize("hasRole('USER')")
