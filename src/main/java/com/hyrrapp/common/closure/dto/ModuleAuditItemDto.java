package com.hyrrapp.common.closure.dto;

import lombok.*;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ModuleAuditItemDto {
    private Integer moduleNumber;
    private String moduleCode;
    private String title;
    private Integer phase;
    private String phaseName;
    private String implementationStatus; // VERIFIED_COMPLETE, IMPLEMENTED_VERIFICATION_INCOMPLETE, PARTIALLY_IMPLEMENTED, NOT_IMPLEMENTED, BLOCKED, NOT_APPLICABLE
    private String verificationStatus;   // PASS, CONDITIONAL, PENDING
    private String evidence;
    private String remainingGaps;
}

