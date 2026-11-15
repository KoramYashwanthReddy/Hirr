package com.hyrrapp.modules.support.matrix.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class MasterServiceInventoryDto {
    private String system;
    private int phase;
    private int module;
    private int roadmapTotalModules;
    private int roadmapTotalPhases;
    private String version;
    private int totalServices;
    private int existingVerifiedServices;
    private int proposedServices;
    private int totalDependencies;
    private int totalContracts;
    private List<ServiceResponsibilityDto> services;
    private List<ServiceDependencyDto> dependencies;
    private List<InteractionContractDto> contracts;
    private MatrixValidationReportDto validationReport;
}

