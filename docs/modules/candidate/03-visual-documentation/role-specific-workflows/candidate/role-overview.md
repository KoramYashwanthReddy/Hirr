# CANDIDATE — candidate

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/candidate/controller/CandidateApplicationDocumentController.java:L22 @PreAuthorize("hasAnyRole('CANDIDATE', 'USER', 'ADMIN', 'SUPER_ADMIN')")
