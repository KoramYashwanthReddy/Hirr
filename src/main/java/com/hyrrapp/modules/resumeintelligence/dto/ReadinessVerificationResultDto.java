package com.hyrrapp.modules.resumeintelligence.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ReadinessVerificationResultDto {
    private String verificationId;
    private LocalDateTime timestamp;
    private ResumeIntelligenceReadinessSummaryDto summary;
    private List<ComponentInventoryItemDto> components;
    private List<ModuleDependencyStatusDto> modules;
    private List<IntegrationRiskDto> risks;
    private ArchitectureDiagnosticDto diagnostics;
}

