# USER permission evidence in jobs

- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L30 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L40 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L60 @PreAuthorize("hasRole('USER')")
- src/main/java/com/hyrrapp/modules/jobs/controller/JobStarController.java:L73 @PreAuthorize("hasRole('USER')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
