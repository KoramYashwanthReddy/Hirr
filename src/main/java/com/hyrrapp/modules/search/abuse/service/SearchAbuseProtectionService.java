package com.hyrrapp.modules.search.abuse.service;

import com.hyrrapp.config.RateLimitService.RateLimitResult;
import com.hyrrapp.modules.search.abuse.dto.SearchAbuseDtos.*;

import java.util.List;

/**
 * Service interface for HUSP Module 84: Search Abuse Detection and Intelligent Query Protection.
 */
public interface SearchAbuseProtectionService {

    SearchAbuseOverviewDto getAbuseOverview();

    List<SearchSecurityIncidentDto> getIncidents(SearchAbuseCategory category, SearchAbuseRiskLevel riskLevel, int limit);

    List<SearchRestrictionDto> getActiveRestrictions();

    SearchRestrictionDto createRestriction(CreateRestrictionRequestDto request, String operatorUsername);

    boolean releaseRestriction(String restrictionId, String operatorUsername);

    QuerySecurityValidationResultDto validateQuerySecurity(QuerySecurityValidationRequestDto request);

    SearchAbuseRuleConfigDto getRuleConfig();

    SearchAbuseRuleConfigDto updateRuleConfig(SearchAbuseRuleConfigDto config);

    boolean isRestricted(String actorId, String clientIp, String scope);

    RateLimitResult checkSearchRateLimit(String endpointType, String actorId, String clientIp, Long tenantId);

    void recordIncident(SearchSecurityIncidentDto incident);
}

