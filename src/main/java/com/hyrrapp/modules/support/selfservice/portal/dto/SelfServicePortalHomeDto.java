package com.hyrrapp.modules.support.selfservice.portal.dto;

import com.hyrrapp.modules.support.knowledge.dto.KnowledgeCategoryDto;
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
public class SelfServicePortalHomeDto {
    private String userRole;
    private String companyId;
    private boolean authenticated;
    private long totalAuthorizedArticles;
    private List<KnowledgeCategoryDto> categories;
    private List<SelfServiceArticleDetailDto> featuredArticles;
    private List<SelfServiceArticleDetailDto> recentlyUpdatedArticles;
    private List<TroubleshootingFlowDto> guidedTroubleshootingFlows;
    private List<String> supportedFeatures;
}

