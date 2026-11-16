# SUPER_ADMIN permission evidence in resumeintelligence

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L78 @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L30 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L63 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L79 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L89 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L100 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L111 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
