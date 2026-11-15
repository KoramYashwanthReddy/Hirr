package com.hyrrapp.modules.support.ai.evaluation.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AiFallbackPolicyDto {
    private String policyId;
    private String operationType;
    private String fallbackStrategy;
    private boolean failClosedOnPrivacy;
    private boolean failClosedOnAuth;
    private String status;
    private LocalDateTime lastUpdated;
}

