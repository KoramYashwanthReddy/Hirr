package com.hyrrapp.modules.hiringmanager.document;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class ApprovalStageSnapshot {
    private Long id;
    private Long requisitionId;
    private Long companyId;
    private Integer stageOrder;
    private String stageName;
    private String approverRole;
    private Long approverUserId;
    private String approverEmail;
    private String approverName;
    @Builder.Default private String status = "PENDING";
    private String decisionNotes;
    private LocalDateTime deadline;
    private LocalDateTime decidedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    @Builder.Default private Long version = 0L;
}
