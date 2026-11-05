package com.hyrrapp.modules.search.highlight;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.highlight.SearchHighlightDtos.*;

import java.util.List;

/**
 * Service interface for HUSP Module 77 — Advanced Search Result Highlighting and Snippet Optimization.
 */
public interface SearchHighlightService {

    HighlightEvidenceDto generateHighlights(HighlightRequest request, UserPrincipal principal);

    HighlightBatchResponse generateBatchHighlights(HighlightBatchRequest request, UserPrincipal principal);

    SearchHighlightConfig getConfiguration(UserPrincipal principal);

    SearchResultSnippetDto generateSnippet(
            String text,
            String field,
            List<String> positiveTerms,
            List<String> exactPhrases,
            int maxSnippetLength
    );
}

