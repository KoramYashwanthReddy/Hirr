package com.hyrrapp.common.acceptance.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AcceptanceDefectDto {
    private String defectId;
    private String campaignId;
    private String title;
    private String dimension;
    private String severity;
    private String status;
    private String rootCause;
    private String remediationNotes;
    private String regressionTestRef;
    private OffsetDateTime createdAt;
}

