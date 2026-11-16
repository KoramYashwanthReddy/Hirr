# SUPER_ADMIN permission evidence in candidate

- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")

Verify global/class checks, custom rules, tenant/company/resource ownership and denied responses.
