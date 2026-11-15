package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityReadinessCheckDto {
    private Long id;
    private String checkId;
    private String checkKey;
    private String category;
    private String checkName;
    private Boolean isBlocker;
    private String status;
    private String verificationCommand;
    private Instant lastEvaluatedAt;
    private String evaluatedBy;
    private String failureDetails;
}
