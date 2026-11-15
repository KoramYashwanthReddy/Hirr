package com.hyrrapp.common.audit.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteRetentionRequest {
    private String policyId;
    @Builder.Default
    private boolean dryRun = true;
    @Builder.Default
    private int batchSize = 500;
}

