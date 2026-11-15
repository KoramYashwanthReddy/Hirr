package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecuteRetentionRequest {

    private String executionNote;
    private Boolean forceOverrideExemptions; // Still blocked by legal holds!
}

