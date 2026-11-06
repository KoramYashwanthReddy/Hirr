package com.hyrrapp.modules.resumeintelligence.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.resumeintelligence.model.ModuleImplementationStatus;
import com.hyrrapp.modules.resumeintelligence.model.ModuleReadinessStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ModuleDependencyStatusDto {
    private int moduleNumber;
    private String moduleName;
    private int phase;
    private String phaseName;
    private List<Integer> dependencies;
    private ModuleImplementationStatus implementationStatus;
    private ModuleReadinessStatus readinessStatus;
    private List<String> blockingPrerequisites;
    private String description;
    private List<String> owningCapabilities;
}

