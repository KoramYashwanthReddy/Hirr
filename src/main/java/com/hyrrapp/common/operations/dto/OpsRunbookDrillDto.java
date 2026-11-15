package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsRunbookDrillEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsRunbookDrillDto {
    private String drillId;
    private String runbookId;
    private String drillType;
    private String environment;
    private String outcome;
    private String executedBy;
    private Integer durationMinutes;
    private String findings;
    private String evidenceHash;
    private Instant executedAt;

    public static OpsRunbookDrillDto fromEntity(OpsRunbookDrillEntity entity) {
        if (entity == null) return null;
        return OpsRunbookDrillDto.builder()
                .drillId(entity.getDrillId())
                .runbookId(entity.getRunbookId())
                .drillType(entity.getDrillType())
                .environment(entity.getEnvironment())
                .outcome(entity.getOutcome())
                .executedBy(entity.getExecutedBy())
                .durationMinutes(entity.getDurationMinutes())
                .findings(entity.getFindings())
                .evidenceHash(entity.getEvidenceHash())
                .executedAt(entity.getExecutedAt())
                .build();
    }
}
