package com.hyrrapp.search.service;

import com.hyrrapp.search.document.SearchEntityType;
import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.engine.SearchEngine;
import com.hyrrapp.search.history.SearchHistoryService;
import com.hyrrapp.search.model.RecentSearchHistory;
import com.hyrrapp.search.repository.RecentSearchHistoryRepository;
import com.hyrrapp.search.security.DefaultSearchAuthorizationService;
import com.hyrrapp.search.security.SearchAuthorizationService;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
public class SearchServiceImpl implements SearchService {

    private final SearchEngine searchEngine;
    private final RecentSearchHistoryRepository recentSearchHistoryRepository;

    @Autowired(required = false)
    private SearchHistoryService searchHistoryService;

    @Autowired(required = false)
    private com.hyrrapp.search.naturallanguage.DeterministicNaturalLanguageSearchService naturalLanguageSearchService;

    private final SearchAuthorizationService authorizationService;

    public SearchServiceImpl(SearchEngine searchEngine, RecentSearchHistoryRepository recentSearchHistoryRepository) {
        this(searchEngine, recentSearchHistoryRepository, new DefaultSearchAuthorizationService());
    }

    @Autowired
    public SearchServiceImpl(
            SearchEngine searchEngine,
            RecentSearchHistoryRepository recentSearchHistoryRepository,
            SearchAuthorizationService authorizationService) {
        this.searchEngine = searchEngine;
        this.recentSearchHistoryRepository = recentSearchHistoryRepository;
        this.authorizationService = authorizationService != null ? authorizationService : new DefaultSearchAuthorizationService();
    }

    @Override
    @Transactional(readOnly = true)
    public GlobalSearchResponse searchGlobal(
            String query,
            String category,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            Integer salaryMin,
            Integer salaryMax,
            String skills,
            String company,
            int page,
            int size,
            String sort,
            SearchPrincipal principal
    ) {
        String cat = (category != null && !category.isBlank()) ? category.toUpperCase() : "ALL";
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        String effectiveQuery = query;
        String effectiveLocation = location;
        String effectiveSkills = skills;
        String effectiveWorkMode = workMode;
        com.hyrrapp.search.naturallanguage.DeterministicQueryInterpretationDto interpretation = null;

        if (naturalLanguageSearchService != null && naturalLanguageSearchService.isNaturalLanguageQuery(query)) {
            interpretation = naturalLanguageSearchService.interpret(query, principal).orElse(null);
            if (interpretation != null) {
                if ((effectiveLocation == null || effectiveLocation.isBlank()) && !interpretation.getExtractedLocations().isEmpty()) {
                    effectiveLocation = interpretation.getExtractedLocations().get(0);
                }
                if ((effectiveSkills == null || effectiveSkills.isBlank()) && !interpretation.getExtractedSkills().isEmpty()) {
                    effectiveSkills = String.join(",", interpretation.getExtractedSkills());
                }
                if ((effectiveWorkMode == null || effectiveWorkMode.isBlank()) && interpretation.getExtractedWorkMode() != null) {
                    effectiveWorkMode = interpretation.getExtractedWorkMode();
                }
                if (interpretation.getCompiledBooleanExpression() != null) {
                    effectiveQuery = interpretation.getCompiledBooleanExpression();
                }
                if ("ALL".equals(cat) && interpretation.getSearchDomain() != null) {
                    if (interpretation.getSearchDomain() == SearchEntityType.JOB) {
                        cat = "JOBS";
                    } else if (interpretation.getSearchDomain() == SearchEntityType.COMPANY) {
                        cat = "COMPANIES";
                    } else if (interpretation.getSearchDomain() == SearchEntityType.CANDIDATE) {
                        cat = "CANDIDATES";
                    }
                }
            }
        }

        Map<String, CategoryResultDto> categories = new LinkedHashMap<>();
        long grandTotal = 0;

        // 1. JOBS
        if ("ALL".equals(cat) || "JOBS".equals(cat)) {
            CategoryResultDto jobs = searchJobs(effectiveQuery, effectiveLocation, effectiveWorkMode, employmentType, experienceLevel, null, effectiveSkills, company, null, salaryMin, salaryMax, null, sort, safePage, safeSize);
            categories.put("jobs", jobs);
            grandTotal += jobs.getTotal();
        }

        // 2. COMPANIES
        if ("ALL".equals(cat) || "COMPANIES".equals(cat)) {
            CategoryResultDto companies = searchCompanies(effectiveQuery, null, effectiveLocation, safePage, safeSize);
            categories.put("companies", companies);
            grandTotal += companies.getTotal();
        }

        // 3. CANDIDATES / TALENT
        boolean hasCandidateAccess = authorizationService.hasDomainAccess(SearchEntityType.CANDIDATE, principal);
        if ("CANDIDATES".equalsIgnoreCase(cat) || "PEOPLE".equalsIgnoreCase(cat)) {
            authorizationService.assertDomainAccess(SearchEntityType.CANDIDATE, principal);
        }
        if ("DOCUMENTS".equalsIgnoreCase(cat)) {
            authorizationService.assertDomainAccess(SearchEntityType.DOCUMENT, principal);
        }
        if (("ALL".equals(cat) || "CANDIDATES".equalsIgnoreCase(cat) || "PEOPLE".equalsIgnoreCase(cat)) && hasCandidateAccess) {
            CategoryResultDto candidates = searchCandidates(effectiveQuery, effectiveLocation, effectiveSkills, null, safePage, safeSize, principal);
            categories.put("candidates", candidates);
            grandTotal += candidates.getTotal();
        }

        return GlobalSearchResponse.builder()
                .query(query != null ? query : "")
                .categories(categories)
                .totalCount(grandTotal)
                .page(safePage)
                .size(safeSize)
                .interpretation(interpretation)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResultDto searchJobs(
            String query,
            String location,
            String workMode,
            String employmentType,
            String experienceLevel,
            String department,
            String skills,
            String company,
            Long companyId,
            Integer salaryMin,
            Integer salaryMax,
            Boolean easyApply,
            String sort,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        List<JobSearchResultDto> items = searchEngine.searchJobs(
                query, location, workMode, employmentType, experienceLevel,
                department, skills, company, companyId, salaryMin, salaryMax,
                easyApply, sort, safePage, safeSize
        );

        long total = searchEngine.countJobs(
                query, location, workMode, employmentType, experienceLevel,
                department, skills, company, companyId, salaryMin, salaryMax,
                easyApply
        );

        return CategoryResultDto.builder()
                .items(items)
                .total(total)
                .page(safePage)
                .size(safeSize)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResultDto searchCompanies(
            String query,
            String industry,
            String location,
            int page,
            int size
    ) {
        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        List<CompanySearchResultDto> items = searchEngine.searchCompanies(query, industry, location, safePage, safeSize);
        long total = searchEngine.countCompanies(query, industry, location);

        return CategoryResultDto.builder()
                .items(items)
                .total(total)
                .page(safePage)
                .size(safeSize)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public CategoryResultDto searchCandidates(
            String query,
            String location,
            String skills,
            Integer minExperience,
            int page,
            int size,
            SearchPrincipal principal
    ) {
        authorizationService.assertDomainAccess(SearchEntityType.CANDIDATE, principal);

        int safePage = Math.max(0, page);
        int safeSize = Math.min(Math.max(1, size), 50);

        List<CandidateSearchResultDto> items = searchEngine.searchCandidates(query, location, skills, minExperience, safePage, safeSize);
        long total = searchEngine.countCandidates(query, location, skills, minExperience);

        return CategoryResultDto.builder()
                .items(items)
                .total(total)
                .page(safePage)
                .size(safeSize)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public FacetResponse getFacets(Long companyId) {
        return searchEngine.getFacets(companyId);
    }

    @Override
    @Transactional(readOnly = true)
    public SearchSuggestionsResponse getSuggestions(String query, SearchPrincipal principal) {
        boolean includeCandidates = authorizationService.hasDomainAccess(SearchEntityType.CANDIDATE, principal);
        return searchEngine.getSuggestions(query, includeCandidates);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentSearchDto> getRecentSearches(Long userId) {
        if (userId == null) {
            return List.of();
        }
        if (searchHistoryService != null) {
            return searchHistoryService.getRecentSearches(userId, 10);
        }
        return recentSearchHistoryRepository.findTop10ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(r -> RecentSearchDto.builder()
                        .id(r.getId())
                        .query(r.getQuery())
                        .category(r.getCategory())
                        .createdAt(r.getCreatedAt())
                        .build())
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public RecentSearchDto saveRecentSearch(Long userId, String query, String category) {
        if (userId == null || query == null || query.isBlank()) {
            return null;
        }

        if (searchHistoryService != null) {
            return searchHistoryService.recordSearch(userId, null, query, category);
        }

        RecentSearchHistory record = RecentSearchHistory.builder()
                .userId(userId)
                .query(query.trim())
                .category(category != null ? category.toUpperCase() : "ALL")
                .createdAt(LocalDateTime.now())
                .build();

        RecentSearchHistory saved = recentSearchHistoryRepository.save(record);

        return RecentSearchDto.builder()
                .id(saved.getId())
                .query(saved.getQuery())
                .category(saved.getCategory())
                .createdAt(saved.getCreatedAt())
                .build();
    }

    @Override
    @Transactional
    public void clearRecentSearches(Long userId) {
        if (userId != null) {
            if (searchHistoryService != null) {
                searchHistoryService.clearRecentSearches(userId);
            } else {
                recentSearchHistoryRepository.deleteByUserId(userId);
            }
        }
    }

    private boolean hasRecruiterOrAdminRole(SearchPrincipal principal) {
        return authorizationService.isRecruiterOrAdmin(principal);
    }
}
