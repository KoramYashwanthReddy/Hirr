package com.hyrrapp.modules.support.gateway.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RateLimitingPolicyDto {
    private String tierName;
    private int requestsPerMinute;
    private int burstCapacity;
    private String keyStrategy;
    private String description;
}

