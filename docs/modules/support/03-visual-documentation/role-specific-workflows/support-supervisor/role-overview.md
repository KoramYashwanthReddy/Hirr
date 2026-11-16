# SUPPORT_SUPERVISOR — support

Status IMPLEMENTED_UNVERIFIED. Absent from global Role enum; mapping UNKNOWN.

Evidence:

- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportAttachmentController.java:L239 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L39 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L57 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L79 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L97 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'SUPPORT_AUDITOR', 'SUPPORT_QUALITY_AUDITOR', 'TECHNICAL_SUPPORT_SPECIALIST', 'BILLING_SUPPORT_SPECIALIST', 'TRUST_SAFETY_SPECIALIST', 'CUSTOMER_SUCCESS_MANAGER', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L119 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L137 @PreAuthorize("hasAnyRole('SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L157 @PreAuthorize("hasAnyRole('SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L181 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/attachment/controller/SupportEvidenceRetentionController.java:L190 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/reply/controller/SupportSavedReplyController.java:L198 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
- src/main/java/com/hyrrapp/modules/support/reply/controller/SupportSavedReplyController.java:L213 @PreAuthorize("hasAnyRole('SUPPORT_AGENT', 'SUPPORT_SUPERVISOR', 'SUPPORT_ADMIN', 'ADMIN', 'SUPER_ADMIN')")
