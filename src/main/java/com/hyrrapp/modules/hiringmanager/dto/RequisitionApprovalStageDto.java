package com.hyrrapp.modules.hiringmanager.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RequisitionApprovalStageDto {

    private Long id;
    private Long requisitionId;
    private Long companyId;
    private Integer stageOrder;
    private String stageName;
    private String approverRole;
    private Long approverUserId;
    private String approverEmail;
    private String approverName;
    private String status;
    private String decisionNotes;
    private LocalDateTime deadline;
    private LocalDateTime decidedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private Long version;
}

