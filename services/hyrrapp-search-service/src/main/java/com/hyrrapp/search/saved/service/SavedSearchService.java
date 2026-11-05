package com.hyrrapp.search.saved.service;

import com.hyrrapp.search.saved.dto.SavedSearchDtos.*;
import com.hyrrapp.search.security.SearchPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SavedSearchService {

    SavedSearchDto createSavedSearch(SearchPrincipal principal, CreateSavedSearchRequest request);

    Page<SavedSearchDto> listSavedSearches(SearchPrincipal principal, String domain, Boolean alertEnabled, Pageable pageable);

    SavedSearchDto getSavedSearch(SearchPrincipal principal, String searchId);

    SavedSearchDto updateSavedSearch(SearchPrincipal principal, String searchId, UpdateSavedSearchRequest request);

    SavedSearchDto duplicateSavedSearch(SearchPrincipal principal, String searchId, String newName);

    void deleteSavedSearch(SearchPrincipal principal, String searchId);

    SavedSearchExecutionResultDto executeSavedSearch(SearchPrincipal principal, String searchId, Pageable pageable);

    SavedSearchDto updateAlertConfig(SearchPrincipal principal, String searchId, UpdateSearchAlertRequest request);

    Page<AlertExecutionHistoryDto> getExecutionHistory(SearchPrincipal principal, String searchId, Pageable pageable);

    AlertEvaluationResultDto evaluateAlertNow(SearchPrincipal principal, String searchId);

    int evaluateAllDueAlerts();
}

