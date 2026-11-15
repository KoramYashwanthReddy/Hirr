package com.hyrrapp.common.loadrecovery.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.OffsetDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DisasterRecoveryDrillDto {
    private String drillId;
    private String experimentId;
    private String drillType;
    private String status;
    private Double rtoSeconds;
    private Double rpoSeconds;
    private Double checksumMatchPercentage;
    private Long reconciledRecordsCount;
    private Integer orphanRecordsDetected;
    private String verificationDetails;
    private OffsetDateTime executedAt;
}

