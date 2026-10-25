package com.hyrrapp.search.service;

import com.hyrrapp.search.dto.*;
import com.hyrrapp.search.engine.SearchEngine;
import com.hyrrapp.search.model.RecentSearchHistory;
import com.hyrrapp.search.repository.RecentSearchHistoryRepository;
import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SearchServiceImpl implements SearchService {

    private final SearchEngine searchEngine;
    private final RecentSearchHistoryRepository recentSearchHistoryRepository;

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

        Map<String, CategoryResultDto> categories = new LinkedHashMap<>();
        long grandTotal = 0;

        // 1. JOBS
        if ("ALL".equals(cat) || "JOBS".equals(cat)) {
            CategoryResultDto jobs = searchJobs(query, location, workMode, employmentType, experienceLevel, null, skills, company, null, salaryMin, salaryMax, null, sort, safePage, safeSize);
            categories.put("jobs", jobs);
            grandTotal += jobs.getTotal();
        }

        // 2. COMPANIES
        if ("ALL".equals(cat) || "COMPANIES".equals(cat)) {
            CategoryResultDto companies = searchCompanies(query, null, location, safePage, safeSize);
            categories.put("companies", companies);
            grandTotal += companies.getTotal();
        }

        // 3. CANDIDATES / TALENT (Only if caller has recruiter/admin permissions)
        boolean isRecruiterOrAdmin = hasRecruiterOrAdminRole(principal);
        if (("ALL".equals(cat) || "CANDIDATES".equals(cat) || "PEOPLE".equals(cat)) && isRecruiterOrAdmin) {
            CategoryResultDto candidates = searchCandidates(query, location, skills, null, safePage, safeSize, principal);
            categories.put("candidates", candidates);
            grandTotal += candidates.getTotal();
        }

        return GlobalSearchResponse.builder()
                .query(query != null ? query : "")
                .categories(categories)
                .totalCount(grandTotal)
                .page(safePage)
                .size(safeSize)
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
        if (!hasRecruiterOrAdminRole(principal)) {
            throw new AccessDeniedException("Recruiter, company admin, or administrator authorization required to search talent database");
        }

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
        boolean includeCandidates = hasRecruiterOrAdminRole(principal);
        return searchEngine.getSuggestions(query, includeCandidates);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentSearchDto> getRecentSearches(Long userId) {
        if (userId == null) {
            return List.of();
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
            recentSearchHistoryRepository.deleteByUserId(userId);
        }
    }

    private boolean hasRecruiterOrAdminRole(SearchPrincipal principal) {
        if (principal == null || principal.getAuthorities() == null) {
            return false;
        }
        return principal.getAuthorities().stream().anyMatch(a -> {
            String auth = a.getAuthority();
            return auth.equals("ROLE_RECRUITER")
                    || auth.equals("ROLE_COMPANY_ADMIN")
                    || auth.equals("ROLE_COMPANY_OWNER")
                    || auth.equals("ROLE_ADMIN")
                    || auth.equals("ROLE_SUPER_ADMIN")
                    || auth.equals("ROLE_INTERNAL_SERVICE");
        });
    }
}
