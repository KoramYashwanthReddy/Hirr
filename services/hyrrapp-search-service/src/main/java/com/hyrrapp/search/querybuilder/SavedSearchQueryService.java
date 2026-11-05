package com.hyrrapp.search.querybuilder;

import com.hyrrapp.search.api.UnifiedSearchResponse;
import com.hyrrapp.search.dto.GlobalSearchResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SavedSearchQueryService {

    SavedSearchQueryDto saveQuery(SearchPrincipal principal, SaveSearchQueryCommand command);

    Page<SavedSearchQueryDto> listSavedQueries(SearchPrincipal principal, String domain, String label, Pageable pageable);

    SavedSearchQueryDto getSavedQuery(SearchPrincipal principal, String queryId);

    SavedSearchQueryDto updateSavedQuery(SearchPrincipal principal, String queryId, UpdateSearchQueryCommand command);

    SavedSearchQueryDto duplicateSavedQuery(SearchPrincipal principal, String queryId, String newName);

    void deleteSavedQuery(SearchPrincipal principal, String queryId);

    UnifiedSearchResponse executeSavedQuery(SearchPrincipal principal, String queryId, Integer page, Integer size, String sort);

    GlobalSearchResponse executeSavedQueryAsGlobal(SearchPrincipal principal, String queryId, Integer page, Integer size, String sort);
}

