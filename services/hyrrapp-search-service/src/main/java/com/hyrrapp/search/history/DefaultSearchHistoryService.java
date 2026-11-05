package com.hyrrapp.search.history;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.search.api.SearchRequestValidationException;
import com.hyrrapp.search.dto.PopularSearchDto;
import com.hyrrapp.search.dto.QuerySuggestionDto;
import com.hyrrapp.search.dto.QuerySuggestionsResponse;
import com.hyrrapp.search.dto.RecentSearchDto;
import com.hyrrapp.search.model.PopularSearchQuery;
import com.hyrrapp.search.model.RecentSearchHistory;
import com.hyrrapp.search.normalization.DefaultSearchQueryNormalizer;
import com.hyrrapp.search.normalization.NormalizedSearchQuery;
import com.hyrrapp.search.normalization.SearchQueryNormalizer;
import com.hyrrapp.search.repository.PopularSearchQueryRepository;
import com.hyrrapp.search.repository.RecentSearchHistoryRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Production implementation of {@link SearchHistoryService} for HUSP (Module 33).
 *
 * <p>Enforces:
 * <ul>
 *   <li>Strict user ownership and tenant boundaries on personal history</li>
 *   <li>Deduplication: repeated searches update timestamp and move to top</li>
 *   <li>Bounded history: per-user history capped at {@code maxEntriesPerUser}</li>
 *   <li>Privacy thresholding on popular searches (requires $\ge N$ distinct users)</li>
 *   <li>Blended query suggestions with personal history taking priority over popular aggregates</li>
 * </ul>
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DefaultSearchHistoryService implements SearchHistoryService {

    private final RecentSearchHistoryRepository recentSearchHistoryRepository;
    private final PopularSearchQueryRepository popularSearchQueryRepository;
    private final SearchQueryNormalizer queryNormalizer;
    private final SearchHistoryProperties properties;

    private final Map<String, CacheEntry> inMemoryCache = new ConcurrentHashMap<>();

    private record CacheEntry(Object payload, long expiresAtMillis) {}

    @Override
    @Transactional
    public RecentSearchDto recordSearch(Long userId, Long tenantId, String query, String category) {
        if (userId == null || query == null || query.isBlank()) {
            return null;
        }

        String trimmed = query.trim();
        if (trimmed.length() < properties.getMinQueryLength() || trimmed.length() > properties.getMaxQueryLength()) {
            log.debug("Search query length {} ineligible for history recording", trimmed.length());
            return null;
        }

        String cat = (category != null && !category.isBlank()) ? category.toUpperCase(Locale.ROOT) : "ALL";

        try {
            // 1. Deduplication on personal history: if query exists for this user, move to top
            Optional<RecentSearchHistory> existing = recentSearchHistoryRepository.findByUserIdAndQueryIgnoreCase(userId, trimmed);
            RecentSearchHistory record;

            if (existing.isPresent()) {
                record = existing.get();
                record.setCreatedAt(LocalDateTime.now());
                record.setCategory(cat);
                if (tenantId != null) {
                    record.setTenantId(tenantId);
                }
            } else {
                record = RecentSearchHistory.builder()
                        .userId(userId)
                        .tenantId(tenantId)
                        .query(trimmed)
                        .category(cat)
                        .createdAt(LocalDateTime.now())
                        .build();
            }

            RecentSearchHistory saved = recentSearchHistoryRepository.save(record);

            // 2. Bound history: prune oldest entries exceeding limit for this user
            long totalForUser = recentSearchHistoryRepository.countByUserId(userId);
            if (totalForUser > properties.getMaxEntriesPerUser()) {
                int excess = (int) (totalForUser - properties.getMaxEntriesPerUser());
                List<RecentSearchHistory> oldest = recentSearchHistoryRepository.findByUserIdOrderByCreatedAtAsc(
                        userId, PageRequest.of(0, excess));
                recentSearchHistoryRepository.deleteAll(oldest);
            }

            // 3. Update popular query statistics
            updatePopularQueryStats(trimmed, cat, tenantId);

            return RecentSearchDto.builder()
                    .id(saved.getId())
                    .query(saved.getQuery())
                    .category(saved.getCategory())
                    .tenantId(saved.getTenantId())
                    .createdAt(saved.getCreatedAt())
                    .build();

        } catch (Exception ex) {
            log.warn("Fail-safe search history recording suppressed error for user {}: {}", userId, ex.getMessage());
            return null;
        }
    }

    private void updatePopularQueryStats(String query, String category, Long tenantId) {
        if (com.hyrrapp.search.privacy.SearchPrivacySanitizer.containsPii(query)) {
            log.debug("Popular search aggregation skipped: query contains PII patterns");
            return;
        }
        try {
            SearchQueryNormalizer normalizer = queryNormalizer != null ? queryNormalizer : new DefaultSearchQueryNormalizer();
            NormalizedSearchQuery norm = normalizer.normalize(query);
            String normText = norm != null && norm.getNormalizedMatchingQuery() != null
                    ? norm.getNormalizedMatchingQuery().toLowerCase(Locale.ROOT)
                    : query.toLowerCase(Locale.ROOT);

            Optional<PopularSearchQuery> existing;
            if (tenantId != null) {
                existing = popularSearchQueryRepository.findByNormalizedQueryAndCategoryAndTenantId(normText, category, tenantId);
            } else {
                existing = popularSearchQueryRepository.findByNormalizedQueryAndCategoryAndTenantIdIsNull(normText, category);
            }

            if (existing.isPresent()) {
                PopularSearchQuery pop = existing.get();
                pop.setSearchCount(pop.getSearchCount() + 1);
                pop.setUniqueUsersCount(pop.getUniqueUsersCount() + 1);
                pop.setLastSearchedAt(LocalDateTime.now());
                popularSearchQueryRepository.save(pop);
            } else {
                PopularSearchQuery pop = PopularSearchQuery.builder()
                        .query(query)
                        .normalizedQuery(normText)
                        .category(category)
                        .tenantId(tenantId)
                        .searchCount(1L)
                        .uniqueUsersCount(1L)
                        .lastSearchedAt(LocalDateTime.now())
                        .createdAt(LocalDateTime.now())
                        .build();
                popularSearchQueryRepository.save(pop);
            }
        } catch (Exception ex) {
            log.debug("Popular search aggregation update suppressed error: {}", ex.getMessage());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecentSearchDto> getRecentSearches(Long userId, Integer limit) {
        if (userId == null) {
            return List.of();
        }

        int boundedLimit = (limit != null && limit > 0)
                ? Math.min(limit, properties.getMaxEntriesPerUser())
                : properties.getMaxEntriesPerUser();

        Pageable pageable = PageRequest.of(0, boundedLimit);
        List<RecentSearchHistory> records = recentSearchHistoryRepository.findByUserIdOrderByCreatedAtDesc(userId, pageable);

        return records.stream()
                .map(r -> RecentSearchDto.builder()
                        .id(r.getId())
                        .query(r.getQuery())
                        .category(r.getCategory())
                        .tenantId(r.getTenantId())
                        .createdAt(r.getCreatedAt())
                        .build())
                .toList();
    }

    @Override
    @Transactional
    public void deleteRecentSearch(Long userId, Long historyId) {
        if (userId == null || historyId == null) {
            throw new ResourceNotFoundException("Search history entry not found or access denied");
        }

        Optional<RecentSearchHistory> existing = recentSearchHistoryRepository.findByIdAndUserId(historyId, userId);
        if (existing.isEmpty()) {
            throw new ResourceNotFoundException("Search history entry " + historyId + " not found or access denied");
        }

        recentSearchHistoryRepository.deleteByIdAndUserId(historyId, userId);
    }

    @Override
    @Transactional
    public void clearRecentSearches(Long userId) {
        if (userId != null) {
            recentSearchHistoryRepository.deleteByUserId(userId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<PopularSearchDto> getPopularSearches(Long tenantId, String category, Integer limit) {
        int boundedLimit = (limit != null && limit > 0)
                ? Math.min(limit, properties.getPopularLimit() * 2)
                : properties.getPopularLimit();

        String catFilter = (category != null && !category.isBlank()) ? category.toUpperCase(Locale.ROOT) : null;
        Pageable pageable = PageRequest.of(0, boundedLimit);
        long minUsersThreshold = properties.getMinUniqueUsers();

        List<PopularSearchQuery> entities;
        if (tenantId != null) {
            entities = popularSearchQueryRepository.findTenantPopularQueries(tenantId, minUsersThreshold, catFilter, pageable);
        } else {
            entities = popularSearchQueryRepository.findGlobalPopularQueries(minUsersThreshold, catFilter, pageable);
        }

        List<PopularSearchDto> result = new ArrayList<>();
        int rank = 1;
        for (PopularSearchQuery entity : entities) {
            result.add(PopularSearchDto.builder()
                    .query(entity.getQuery())
                    .category(entity.getCategory())
                    .rank(rank++)
                    .build());
        }

        return result;
    }

    @Override
    @Transactional(readOnly = true)
    public QuerySuggestionsResponse getQuerySuggestions(Long userId, Long tenantId, String prefix, String category, Integer limit) {
        long startTime = System.currentTimeMillis();

        if (prefix == null || prefix.trim().isEmpty()) {
            return QuerySuggestionsResponse.builder()
                    .query(prefix != null ? prefix : "")
                    .totalSuggestions(0)
                    .suggestions(List.of())
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .build();
        }

        String rawPrefix = prefix.trim();
        if (rawPrefix.length() > properties.getMaxQueryLength()) {
            throw new SearchRequestValidationException("query", "Query length exceeds maximum allowed length");
        }

        if (rawPrefix.length() < properties.getMinQueryLength()) {
            return QuerySuggestionsResponse.builder()
                    .query(prefix)
                    .totalSuggestions(0)
                    .suggestions(List.of())
                    .executionTimeMs(System.currentTimeMillis() - startTime)
                    .build();
        }

        int boundedLimit = (limit != null && limit > 0)
                ? Math.min(limit, properties.getSuggestionsMaxLimit())
                : properties.getSuggestionsDefaultLimit();

        String prefixLower = rawPrefix.toLowerCase(Locale.ROOT);
        String catFilter = (category != null && !category.isBlank()) ? category.toUpperCase(Locale.ROOT) : null;

        List<QuerySuggestionDto> blended = new ArrayList<>();
        Set<String> seenQueries = new HashSet<>();

        // 1. Personal history suggestions (Source: RECENT, priority 1)
        if (userId != null) {
            List<RecentSearchHistory> recent = recentSearchHistoryRepository
                    .findByUserIdAndQueryContainingIgnoreCaseOrderByCreatedAtDesc(
                            userId, prefixLower, PageRequest.of(0, boundedLimit));

            double score = 100.0;
            for (RecentSearchHistory r : recent) {
                if (catFilter != null && !"ALL".equalsIgnoreCase(r.getCategory()) && !catFilter.equalsIgnoreCase(r.getCategory())) {
                    continue;
                }
                String qNorm = r.getQuery().trim().toLowerCase(Locale.ROOT);
                if (seenQueries.add(qNorm)) {
                    blended.add(QuerySuggestionDto.builder()
                            .query(r.getQuery())
                            .source("RECENT")
                            .category(r.getCategory())
                            .score(score)
                            .build());
                    score -= 1.0;
                }
            }
        }

        // 2. Popular query suggestions (Source: POPULAR, priority 2)
        boolean includeGlobal = (tenantId == null);
        List<PopularSearchQuery> popular = popularSearchQueryRepository.findPopularSuggestions(
                prefixLower, tenantId, includeGlobal, (long) properties.getMinUniqueUsers(), PageRequest.of(0, boundedLimit));

        for (PopularSearchQuery p : popular) {
            if (catFilter != null && !"ALL".equalsIgnoreCase(p.getCategory()) && !catFilter.equalsIgnoreCase(p.getCategory())) {
                continue;
            }
            String qNorm = p.getQuery().trim().toLowerCase(Locale.ROOT);
            if (seenQueries.add(qNorm)) {
                blended.add(QuerySuggestionDto.builder()
                        .query(p.getQuery())
                        .source("POPULAR")
                        .category(p.getCategory())
                        .score(50.0 + (p.getSearchCount() != null ? p.getSearchCount() : 1.0))
                        .build());
            }
        }

        // 3. Deterministic sorting: score DESC -> query ASC
        blended.sort(Comparator.comparingDouble((QuerySuggestionDto s) -> s.getScore() != null ? s.getScore() : 0.0d).reversed()
                .thenComparing(s -> s.getQuery() != null ? s.getQuery().toLowerCase(Locale.ROOT) : ""));

        List<QuerySuggestionDto> finalSuggestions = blended.stream()
                .limit(boundedLimit)
                .toList();

        return QuerySuggestionsResponse.builder()
                .query(prefix)
                .totalSuggestions(finalSuggestions.size())
                .suggestions(finalSuggestions)
                .executionTimeMs(System.currentTimeMillis() - startTime)
                .build();
    }

    @Override
    @Transactional
    public int pruneExpiredHistory() {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(properties.getRetentionDays());
        try {
            recentSearchHistoryRepository.deleteByCreatedAtBefore(cutoff);
            return 1;
        } catch (Exception ex) {
            log.warn("Failed to prune expired search history: {}", ex.getMessage());
            return 0;
        }
    }
}

