package com.hyrrapp.modules.search.service;

import com.hyrrapp.modules.search.dto.GlobalSearchResponse;

public interface GlobalSearchService {
    GlobalSearchResponse searchGlobal(String query, String categoryFilter, int limitPerCategory);
}
