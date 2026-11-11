package com.hyrrapp.modules.referral.privacy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecuteRetentionSweepRequest {

    @Builder.Default
    private boolean dryRun = false;

    @Builder.Default
    private int batchSize = 100;
}

