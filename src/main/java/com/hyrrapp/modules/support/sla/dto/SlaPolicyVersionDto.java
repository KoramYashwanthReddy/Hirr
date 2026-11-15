package com.hyrrapp.modules.support.sla.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SlaPolicyVersionDto {

    private String id;
    private String policyId;
    private int versionNumber;
    private String snapshotJson;
    private String changedBy;
    private String changeReason;
    private Instant createdAt;
}

