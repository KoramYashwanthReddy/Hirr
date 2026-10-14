package com.hyrrapp.modules.integration.dto;

import com.hyrrapp.modules.integration.model.IntegrationScope;
import com.hyrrapp.modules.integration.model.ReadinessStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class IntegrationRoadmapModuleDto {
    private Integer moduleNumber;
    private String phaseName;
    private String title;
    private ReadinessStatus status;
    private IntegrationScope primaryScope;
    private String summary;
    private String architecturalContract;
    private List<Integer> dependencies;
    private List<String> targetRoles;
}
