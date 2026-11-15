package com.hyrrapp.modules.support.architecture.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CandidateServiceDto {
    private String serviceId;
    private String name;
    private String classification;
    private String rationale;
    private List<String> includedContexts;
    private String scalingStrategy;
    private String storageIsolation;
    private String operationalRisk;
}

