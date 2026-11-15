package com.hyrrapp.modules.jobs.responsiveness.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentDurationUnit;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class RecruiterResponseCommitmentDto implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long companyId;
    private Long jobId;
    private CommitmentScope scope;
    private Integer expectedDurationValue;
    private CommitmentDurationUnit expectedDurationUnit;
    private String durationFormatted;
    private String candidateExplanation;
    private CommitmentLifecycleStatus status;
    private LocalDateTime effectiveFrom;
    private LocalDateTime effectiveTo;
    private Boolean isCurrentlyEffective;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    public static RecruiterResponseCommitmentDto fromEntity(RecruiterResponseCommitment entity) {
        if (entity == null) return null;
        LocalDateTime now = LocalDateTime.now();
        return RecruiterResponseCommitmentDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .jobId(entity.getJobId())
                .scope(entity.getScope())
                .expectedDurationValue(entity.getExpectedDurationValue())
                .expectedDurationUnit(entity.getExpectedDurationUnit())
                .durationFormatted(entity.formatDuration())
                .candidateExplanation(entity.getCandidateExplanation())
                .status(entity.getStatus())
                .effectiveFrom(entity.getEffectiveFrom())
                .effectiveTo(entity.getEffectiveTo())
                .isCurrentlyEffective(entity.isCurrentlyEffective(now))
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }
}

