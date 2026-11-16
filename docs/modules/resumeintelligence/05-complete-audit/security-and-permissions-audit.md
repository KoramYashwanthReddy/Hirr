# resumeintelligence security audit

- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L78 RECRUITER @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L78 ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/alignment/controller/ResumeJobAlignmentController.java:L78 SUPER_ADMIN @PreAuthorize("hasAnyRole('RECRUITER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L30 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/controller/ResumeIntelligenceAdminController.java:L30 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L63 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L63 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L63 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L79 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L79 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L79 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L89 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L89 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L89 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L100 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L100 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L100 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L111 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L111 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/duplicate/controller/ResumeDuplicateDetectionController.java:L111 RECRUITER @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'RECRUITER')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L32 ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/resumeintelligence/monitoring/controller/ResumeProcessingMonitoringController.java:L32 SUPER_ADMIN @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")

No unmapped literal found in scanned annotations.

Verify global security, tenant/resource ownership and denied behavior.
