package com.hyrrapp.modules.search.saved.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SavedSearchService {

    SavedSearchDto createSavedSearch(UserPrincipal principal, CreateSavedSearchRequest request);

    Page<SavedSearchDto> listSavedSearches(UserPrincipal principal, String domain, Boolean alertEnabled, Pageable pageable);

    SavedSearchDto getSavedSearch(UserPrincipal principal, String searchId);

    SavedSearchDto updateSavedSearch(UserPrincipal principal, String searchId, UpdateSavedSearchRequest request);

    SavedSearchDto duplicateSavedSearch(UserPrincipal principal, String searchId, String newName);

    void deleteSavedSearch(UserPrincipal principal, String searchId);

    SavedSearchExecutionResultDto executeSavedSearch(UserPrincipal principal, String searchId, Pageable pageable);

    SavedSearchDto updateAlertConfig(UserPrincipal principal, String searchId, UpdateSearchAlertRequest request);

    Page<AlertExecutionHistoryDto> getExecutionHistory(UserPrincipal principal, String searchId, Pageable pageable);

    AlertEvaluationResultDto evaluateAlertNow(UserPrincipal principal, String searchId);

    int evaluateAllDueAlerts();
}

