package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SloAlertDto {
    private Long id;
    private String alertId;
    private String ruleId;
    private String sloId;
    private String title;
    private String description;
    private String severity;
    private String componentName;
    private String state;
    private String dedupFingerprint;
    private BigDecimal observedValue;
    private BigDecimal thresholdValue;
    private Integer occurrenceCount;
    private Instant firedAt;
    private Instant acknowledgedAt;
    private Instant resolvedAt;
    private String acknowledgedBy;
    private String resolvedBy;
    private String acknowledgmentNotes;
    private String evidenceChecksumSha256;
}

