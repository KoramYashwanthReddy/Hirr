package com.hyrrapp.modules.support.selfservice.portal.dto;

import com.hyrrapp.modules.support.selfservice.dto.TroubleshootingFlowDto;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SelfServiceContextualHelpDto {
    private String featureContext;
    private String userRole;
    private String companyId;
    private String recommendationBasis; // DETERMINISTIC_METADATA or AI_COPILOT_ASSISTED
    private List<SelfServiceArticleDetailDto> articles;
    private List<TroubleshootingFlowDto> troubleshootingFlows;
    private String supportCenterRoute;
}

