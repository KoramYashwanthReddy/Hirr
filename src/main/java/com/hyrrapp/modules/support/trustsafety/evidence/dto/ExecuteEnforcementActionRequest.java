package com.hyrrapp.modules.support.trustsafety.evidence.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ExecuteEnforcementActionRequest {

    private String idempotencyKey;
    private String executionNotes;
}

