package com.hyrrapp.modules.support.trustsafety.appeals.dto;

import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExecuteAppealFollowUpRequest {

    private String idempotencyKey;

    private String executionNotes;
}

