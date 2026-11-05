package com.hyrrapp.search.api;

import com.hyrrapp.search.booleanquery.ast.BooleanExpressionNode;
import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.interpretation.InterpretedSearchQuery;
import com.hyrrapp.search.navigation.SearchSortOption;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.planning.DomainExecutionPlan;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.Builder;
import lombok.Value;

import java.util.List;
import java.util.Map;

/**
 * Immutable, server-validated search execution criteria passed across the search execution boundary.
 */
@Value
@Builder(toBuilder = true)
public class ValidatedSearchCriteria {

    String correlationId;
    String sanitizedQuery;
    NormalizedSearchQuery normalizedQuery;
    InterpretedSearchQuery interpretedQuery;
    BooleanExpressionNode booleanExpression; // Optional parsed AST for Boolean queries (Module 61)
    com.hyrrapp.search.naturallanguage.DeterministicQueryInterpretationDto naturalLanguageInterpretation; // Module 62
    List<SearchEntityType> entityTypes;
    List<SearchFilterCriterion> filters;
    Map<String, Object> normalizedFilterMap;
    int page;
    int size;
    String sort;
    SearchSortOption sortOption;
    List<String> requestedFacets;
    Long effectiveTenantId;
    SearchPrincipal principal;
    DomainExecutionPlan activeDomainPlan;
}

