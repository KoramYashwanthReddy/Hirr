package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.EnforcementActionType;
import com.hyrrapp.modules.fraudqueue.model.EnforcementScope;
import com.hyrrapp.modules.fraudqueue.model.EnforcementStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EnforcementActionDto {
    private Long id;
    private String actionReference;
    private Long caseId;
    private Long companyId;
    private EnforcementActionType actionType;
    private EnforcementScope scope;
    private String targetId;
    private EnforcementStatus status;
    private Boolean requiresDualControl;
    private String policyBasis;
    private String justification;
    private Long proposerUserId;
    private LocalDateTime proposedAt;
    private Long approverUserId;
    private LocalDateTime approvedAt;
    private LocalDateTime executedAt;
    private String executionNotes;
    private String rejectionReason;
    private String revocationReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

