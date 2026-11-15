package com.hyrrapp.common.slo.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SliDefinitionDto {
    private Long id;
    private String sliId;
    private String name;
    private String workflow;
    private String measurementType;
    private String numeratorSource;
    private String denominatorSource;
    private String successCriteria;
    private String targetUnit;
    private Integer aggregationIntervalSeconds;
    private String ownerTeam;
    private Boolean isActive;
    private String provenance;
    private Instant createdAt;
}

