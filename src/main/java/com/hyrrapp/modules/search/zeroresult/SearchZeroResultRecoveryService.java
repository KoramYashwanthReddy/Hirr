package com.hyrrapp.modules.search.zeroresult;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.zeroresult.SearchZeroResultDtos.*;

/**
 * Service interface for HUSP Module 78 — Zero-Result Recovery and Alternative Query Recommendations.
 */
public interface SearchZeroResultRecoveryService {

    RecoveryAnalysisResponse analyzeUnsuccessfulSearch(RecoveryAnalysisRequest request, UserPrincipal principal);

    RecoveryPreviewResponse previewAlternativeQuery(RecoveryPreviewRequest request, UserPrincipal principal);

    void recordRecoveryAction(RecordRecoveryActionRequest request, UserPrincipal principal);

    ZeroResultRecoveryConfig getConfiguration(UserPrincipal principal);
}

