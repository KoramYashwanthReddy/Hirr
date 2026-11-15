package com.hyrrapp.common.migration.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CutoverReadinessDto {
    private String cutoverId;
    private String migrationId;
    private String readinessStatus;
    private String approvedBy;
    private OffsetDateTime approvedAt;
    private String twoPersonApprover;
    private Boolean isCutoverPermitted;
    private List<String> checklist;
    private String cutoverNotes;
    private OffsetDateTime createdAt;
}

