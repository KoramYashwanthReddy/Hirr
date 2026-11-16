# company business rule evidence

Role source lines:

- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L21 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L21 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L21 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR')")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L64 @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REQUEST_CHANGES')")
- src/main/java/com/hyrrapp/modules/company/controller/AdminVerificationCenterController.java:L74 @PreAuthorize("@verificationSecurity.canMakeDecision(#caseId, 'REJECT')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L92 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L92 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L92 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L108 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L108 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L108 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'MODERATOR') or @verificationSecurity.hasPermission('verification.duplicate.review')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L121 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') or hasAuthority('verification.conflict.resolve')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L121 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN') or hasAuthority('verification.conflict.resolve')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L165 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyDuplicateController.java:L165 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L32 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L49 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")
- src/main/java/com/hyrrapp/modules/company/controller/CompanyJobController.java:L56 @PreAuthorize("hasAnyRole('ADMIN', 'SUPER_ADMIN', 'COMPANY_OWNER', 'COMPANY_ADMIN', 'RECRUITER', 'HIRING_MANAGER', 'INTERVIEWER')")

Enum/status types:

- src/main/java/com/hyrrapp/modules/company/entity/ActivationStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/CompanyMemberStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/CompanyOperationalStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/CompanyType.java
- src/main/java/com/hyrrapp/modules/company/entity/DepartmentStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/DuplicateCheckStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/DuplicateInvestigationStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/IdempotencyOperationStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/InvitationStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/OwnershipTransferStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationBulkActionType.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationBulkItemStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationBulkOperationStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationCaseStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationDocumentStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationDocumentType.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationEscalationTriggerType.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationJobStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationJobType.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationMessageReadState.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationSlaDurationType.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationSlaStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationStageStatus.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationStageType.java
- src/main/java/com/hyrrapp/modules/company/entity/VerificationStatus.java

Transitions require method-level verification.
