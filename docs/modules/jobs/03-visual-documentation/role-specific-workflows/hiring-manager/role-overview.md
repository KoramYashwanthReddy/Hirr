# HIRING_MANAGER — jobs

Status IMPLEMENTED_UNVERIFIED. Present in global Role enum.

Evidence:

- src/main/java/com/hyrrapp/modules/jobs/responsiveness/controller/RecruiterResponsivenessController.java:L23 @PreAuthorize("hasAnyRole('RECRUITER', 'HIRING_MANAGER', 'COMPANY_ADMIN', 'COMPANY_OWNER', 'ADMIN', 'SUPER_ADMIN')")
