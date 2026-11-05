package com.hyrrapp.search.zeroresult;

import com.hyrrapp.search.security.SearchPrincipal;
import com.hyrrapp.search.zeroresult.SearchZeroResultDtos.*;

/**
 * Service interface for HUSP Module 78 in Search Microservice.
 */
public interface SearchZeroResultRecoveryService {

    RecoveryAnalysisResponse analyzeUnsuccessfulSearch(RecoveryAnalysisRequest request, SearchPrincipal principal);

    RecoveryPreviewResponse previewAlternativeQuery(RecoveryPreviewRequest request, SearchPrincipal principal);

    void recordRecoveryAction(RecordRecoveryActionRequest request, SearchPrincipal principal);

    ZeroResultRecoveryConfig getConfiguration(SearchPrincipal principal);
}

