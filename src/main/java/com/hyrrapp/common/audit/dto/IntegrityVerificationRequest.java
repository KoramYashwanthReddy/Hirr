package com.hyrrapp.common.audit.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrityVerificationRequest {
    @Builder.Default
    private String partitionKey = "GLOBAL";
    private Long startSequence;
    private Long endSequence;
}

