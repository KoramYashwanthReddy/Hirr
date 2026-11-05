package com.hyrrapp.search.highlight;

import com.hyrrapp.search.highlight.SearchHighlightDtos.*;
import com.hyrrapp.search.security.SearchPrincipal;

import java.util.List;

/**
 * Service interface for HUSP Module 77 in Search Service.
 */
public interface SearchHighlightService {

    HighlightEvidenceDto generateHighlights(HighlightRequest request, SearchPrincipal principal);

    HighlightBatchResponse generateBatchHighlights(HighlightBatchRequest request, SearchPrincipal principal);

    SearchHighlightConfig getConfiguration(SearchPrincipal principal);

    SearchResultSnippetDto generateSnippet(
            String text,
            String field,
            List<String> positiveTerms,
            List<String> exactPhrases,
            int maxSnippetLength
    );
}

