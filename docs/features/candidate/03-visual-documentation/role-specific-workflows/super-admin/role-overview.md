# SUPER_ADMIN — candidate

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
