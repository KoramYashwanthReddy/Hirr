package com.hyrrapp.search.ranking.config;

import com.hyrrapp.search.ranking.SearchRankingProperties;

import java.util.List;
import java.util.Map;

/**
 * Service contract for HUSP ranking configuration and feature management (Module 30).
 */
public interface SearchRankingConfigurationService {

    RankingConfigurationSnapshotDto getSnapshot();

    boolean isRankingEnabled();

    boolean isCandidateRankingEnabled();

    boolean isJobRankingEnabled();

    boolean isCompanyRankingEnabled();

    boolean isDocumentRankingEnabled();

    boolean isCrossDomainDiversificationEnabled();

    boolean isCrossDomainDeduplicationEnabled();

    SearchRankingProperties.CrossDomainProperties getCrossDomainProperties();

    RankingConfigurationSnapshotDto updateConfiguration(RankingConfigurationUpdateCommand command, String actorEmail);

    Map<String, Boolean> getFeatureFlags();

    RankingConfigurationSnapshotDto toggleFeatureFlag(String flagKey, boolean enabled, String actorEmail);

    RankingConfigurationSnapshotDto resetToDefaults(String actorEmail);

    List<SearchRankingAuditRecord> getAuditLog();
}

