package com.hyrrapp.modules.support.knowledge.search.service;

import com.hyrrapp.modules.support.knowledge.search.dto.NaturalLanguageSearchRequest;
import com.hyrrapp.modules.support.knowledge.search.dto.NaturalLanguageSearchResponse;

public interface NaturalLanguageKnowledgeSearchService {

    NaturalLanguageSearchResponse searchArticles(
            NaturalLanguageSearchRequest request,
            String userId,
            String userRole,
            String companyId
    );
}

