package com.hyrrapp.common.continuity.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContinuityBiaFunctionDto {
    private Long id;
    private String functionKey;
    private String name;
    private String tier;
    private String description;
    private String failureImpact;
    private String upstreamDependencies;
    private String downstreamDependencies;
    private String status;
    private Instant createdAt;
}
