package com.hyrrapp.modules.fraudring.service;

import com.hyrrapp.modules.fraudring.dto.*;
import com.hyrrapp.modules.fraudring.model.ClusterSeverity;
import com.hyrrapp.modules.fraudring.model.ClusterStatus;
import com.hyrrapp.modules.fraudring.model.FraudRingPatternCategory;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface FraudRingAnalysisService {

    FraudRingAnalysisRunDto triggerAnalysis(Authentication authentication, Long companyId, TriggerAnalysisRequest request);

    Page<FraudRingClusterDto> getClusters(
            Authentication authentication,
            Long companyId,
            ClusterSeverity severity,
            ClusterStatus status,
            FraudRingPatternCategory pattern,
            Pageable pageable);

    FraudRingClusterDetailDto getClusterDetail(Authentication authentication, Long companyId, Long clusterId);

    FraudRingClusterDto updateClusterStatus(
            Authentication authentication,
            Long companyId,
            Long clusterId,
            UpdateClusterStatusRequest request);

    Page<FraudRingAnalysisRunDto> getAnalysisRuns(Authentication authentication, Long companyId, Pageable pageable);

    FraudRingAnalysisRunDto getAnalysisRun(Authentication authentication, Long companyId, String runReference);

    FraudRingMetricsDto getMetrics(Authentication authentication, Long companyId);
}

