package com.hyrrapp.modules.application.transparency.dto;

import com.hyrrapp.modules.application.transparency.entity.ApplicationResponseCommitment;
import com.hyrrapp.modules.application.transparency.enums.CommitmentStatus;
import com.hyrrapp.modules.application.transparency.enums.CommitmentType;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ResponseCommitmentDto {

    private Long id;
    private Long applicationId;
    private Long companyId;
    private CommitmentType commitmentType;
    private String commitmentTypeDisplayName;
    private LocalDateTime expectedResponseDate;
    private CommitmentStatus status;
    private CommitmentStatus computedStatus;
    private boolean isOverdue;
    private String candidateExplanation;
    private String revisionReason;
    private LocalDateTime previousExpectedDate;
    private Integer revisionCount;
    private LocalDateTime metAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static ResponseCommitmentDto fromEntity(ApplicationResponseCommitment entity) {
        if (entity == null) return null;
        boolean overdue = entity.isOverdueNow();
        CommitmentStatus computed = entity.getComputedStatus();

        return ResponseCommitmentDto.builder()
                .id(entity.getId())
                .applicationId(entity.getApplication() != null ? entity.getApplication().getId() : null)
                .companyId(entity.getCompanyId())
                .commitmentType(entity.getCommitmentType())
                .commitmentTypeDisplayName(entity.getCommitmentType() != null ? entity.getCommitmentType().getDisplayName() : null)
                .expectedResponseDate(entity.getExpectedResponseDate())
                .status(entity.getStatus())
                .computedStatus(computed)
                .isOverdue(overdue)
                .candidateExplanation(entity.getCandidateExplanation())
                .revisionReason(entity.getRevisionReason())
                .previousExpectedDate(entity.getPreviousExpectedDate())
                .revisionCount(entity.getRevisionCount() != null ? entity.getRevisionCount() : 0)
                .metAt(entity.getMetAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

