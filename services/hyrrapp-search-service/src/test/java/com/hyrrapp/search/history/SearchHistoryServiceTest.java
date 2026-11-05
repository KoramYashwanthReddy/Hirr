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
import com.hyrrapp.search.repository.PopularSearchQueryRepository;
import com.hyrrapp.search.repository.RecentSearchHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class SearchHistoryServiceTest {

    @Mock
    private RecentSearchHistoryRepository recentSearchHistoryRepository;

    @Mock
    private PopularSearchQueryRepository popularSearchQueryRepository;

    private SearchHistoryProperties properties;
    private DefaultSearchHistoryService service;

    @BeforeEach
    void setUp() {
        properties = new SearchHistoryProperties();
        properties.setMaxEntriesPerUser(5);
        properties.setMinQueryLength(2);
        properties.setMaxQueryLength(100);
        properties.setRetentionDays(30);
        properties.setMinSearchCount(2);
        properties.setMinUniqueUsers(2);
        properties.setPopularLimit(10);
        properties.setSuggestionsDefaultLimit(10);
        properties.setSuggestionsMaxLimit(25);

        service = new DefaultSearchHistoryService(
                recentSearchHistoryRepository,
                popularSearchQueryRepository,
                new DefaultSearchQueryNormalizer(),
                properties
        );
    }

    @Test
    @DisplayName("recordSearch saves new eligible query with user ownership")
    void recordSearchSavesNewQuery() {
        when(recentSearchHistoryRepository.findByUserIdAndQueryIgnoreCase(101L, "Java Architect"))
                .thenReturn(Optional.empty());

        RecentSearchHistory savedEntity = RecentSearchHistory.builder()
                .id(1L)
                .userId(101L)
                .tenantId(10L)
                .query("Java Architect")
                .category("JOBS")
                .createdAt(LocalDateTime.now())
                .build();
        when(recentSearchHistoryRepository.save(any(RecentSearchHistory.class))).thenReturn(savedEntity);
        when(recentSearchHistoryRepository.countByUserId(101L)).thenReturn(1L);

        RecentSearchDto dto = service.recordSearch(101L, 10L, "Java Architect", "JOBS");

        assertThat(dto).isNotNull();
        assertThat(dto.getId()).isEqualTo(1L);
        assertThat(dto.getQuery()).isEqualTo("Java Architect");
        assertThat(dto.getCategory()).isEqualTo("JOBS");
        assertThat(dto.getTenantId()).isEqualTo(10L);

        verify(recentSearchHistoryRepository).save(any(RecentSearchHistory.class));
    }

    @Test
    @DisplayName("recordSearch ignores queries below minQueryLength or above maxQueryLength")
    void recordSearchIgnoresLengthViolations() {
        RecentSearchDto shortDto = service.recordSearch(101L, 10L, "a", "JOBS");
        assertThat(shortDto).isNull();

        String longQuery = "k".repeat(101);
        RecentSearchDto longDto = service.recordSearch(101L, 10L, longQuery, "JOBS");
        assertThat(longDto).isNull();

        RecentSearchDto blankDto = service.recordSearch(101L, 10L, "   ", "JOBS");
        assertThat(blankDto).isNull();

        verifyNoInteractions(recentSearchHistoryRepository);
    }

    @Test
    @DisplayName("recordSearch deduplicates query by moving existing entry to most recent position")
    void recordSearchDeduplicatesByMovingToTop() {
        LocalDateTime oldTime = LocalDateTime.now().minusDays(2);
        RecentSearchHistory existing = RecentSearchHistory.builder()
                .id(5L)
                .userId(101L)
                .query("Java Architect")
                .category("JOBS")
                .createdAt(oldTime)
                .build();

        when(recentSearchHistoryRepository.findByUserIdAndQueryIgnoreCase(101L, "Java Architect"))
                .thenReturn(Optional.of(existing));
        when(recentSearchHistoryRepository.save(existing)).thenReturn(existing);
        when(recentSearchHistoryRepository.countByUserId(101L)).thenReturn(1L);

        RecentSearchDto dto = service.recordSearch(101L, 10L, "Java Architect", "JOBS");

        assertThat(dto).isNotNull();
        assertThat(existing.getCreatedAt()).isAfter(oldTime);
        verify(recentSearchHistoryRepository).save(existing);
    }

    @Test
    @DisplayName("recordSearch prunes oldest records when user history exceeds maxEntriesPerUser")
    void recordSearchPrunesOldestWhenExceedingLimit() {
        when(recentSearchHistoryRepository.findByUserIdAndQueryIgnoreCase(eq(101L), anyString()))
                .thenReturn(Optional.empty());

        RecentSearchHistory savedEntity = RecentSearchHistory.builder()
                .id(10L)
                .userId(101L)
                .query("New Query")
                .category("JOBS")
                .createdAt(LocalDateTime.now())
                .build();
        when(recentSearchHistoryRepository.save(any(RecentSearchHistory.class))).thenReturn(savedEntity);

        // Limit is 5, count is 6 -> 1 excess item to delete
        when(recentSearchHistoryRepository.countByUserId(101L)).thenReturn(6L);
        RecentSearchHistory oldest = RecentSearchHistory.builder().id(1L).userId(101L).build();
        when(recentSearchHistoryRepository.findByUserIdOrderByCreatedAtAsc(eq(101L), any(Pageable.class)))
                .thenReturn(List.of(oldest));

        service.recordSearch(101L, null, "New Query", "JOBS");

        verify(recentSearchHistoryRepository).deleteAll(List.of(oldest));
    }

    @Test
    @DisplayName("getRecentSearches returns bounded list ordered by most recent first")
    void getRecentSearchesReturnsBoundedList() {
        RecentSearchHistory r1 = RecentSearchHistory.builder()
                .id(2L).userId(101L).query("Kubernetes").category("JOBS").createdAt(LocalDateTime.now()).build();
        RecentSearchHistory r2 = RecentSearchHistory.builder()
                .id(1L).userId(101L).query("Spring Boot").category("JOBS").createdAt(LocalDateTime.now().minusMinutes(5)).build();

        when(recentSearchHistoryRepository.findByUserIdOrderByCreatedAtDesc(eq(101L), any(Pageable.class)))
                .thenReturn(List.of(r1, r2));

        List<RecentSearchDto> list = service.getRecentSearches(101L, 10);

        assertThat(list).hasSize(2);
        assertThat(list.get(0).getQuery()).isEqualTo("Kubernetes");
        assertThat(list.get(1).getQuery()).isEqualTo("Spring Boot");
    }

    @Test
    @DisplayName("deleteRecentSearch succeeds when history entry belongs to authenticated user")
    void deleteRecentSearchSucceedsForOwner() {
        RecentSearchHistory record = RecentSearchHistory.builder()
                .id(50L).userId(101L).query("Kafka").build();
        when(recentSearchHistoryRepository.findByIdAndUserId(50L, 101L))
                .thenReturn(Optional.of(record));

        service.deleteRecentSearch(101L, 50L);

        verify(recentSearchHistoryRepository).deleteByIdAndUserId(50L, 101L);
    }

    @Test
    @DisplayName("deleteRecentSearch throws ResourceNotFoundException when entry belongs to another user")
    void deleteRecentSearchUnauthorizedThrowsResourceNotFound() {
        when(recentSearchHistoryRepository.findByIdAndUserId(50L, 101L))
                .thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.deleteRecentSearch(101L, 50L))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("not found or access denied");

        verify(recentSearchHistoryRepository, never()).deleteByIdAndUserId(anyLong(), anyLong());
    }

    @Test
    @DisplayName("clearRecentSearches deletes all history for user")
    void clearRecentSearchesDeletesAllForUser() {
        service.clearRecentSearches(101L);

        verify(recentSearchHistoryRepository).deleteByUserId(101L);
    }

    @Test
    @DisplayName("getPopularSearches returns queries meeting privacy threshold and computes rank")
    void getPopularSearchesEnforcesPrivacyThreshold() {
        PopularSearchQuery p1 = PopularSearchQuery.builder()
                .id(1L).query("Full Stack Engineer").category("JOBS").searchCount(10L).uniqueUsersCount(5L).build();
        PopularSearchQuery p2 = PopularSearchQuery.builder()
                .id(2L).query("Data Platform").category("JOBS").searchCount(6L).uniqueUsersCount(3L).build();

        when(popularSearchQueryRepository.findGlobalPopularQueries(eq(2L), isNull(), any(Pageable.class)))
                .thenReturn(List.of(p1, p2));

        List<PopularSearchDto> popular = service.getPopularSearches(null, null, 10);

        assertThat(popular).hasSize(2);
        assertThat(popular.get(0).getQuery()).isEqualTo("Full Stack Engineer");
        assertThat(popular.get(0).getRank()).isEqualTo(1);
        assertThat(popular.get(1).getQuery()).isEqualTo("Data Platform");
        assertThat(popular.get(1).getRank()).isEqualTo(2);
    }

    @Test
    @DisplayName("getPopularSearches queries tenant-scoped queries when tenantId is provided")
    void getPopularSearchesScopesToTenant() {
        PopularSearchQuery p = PopularSearchQuery.builder()
                .id(10L).query("Internal Systems").category("ALL").tenantId(99L).searchCount(4L).uniqueUsersCount(2L).build();

        when(popularSearchQueryRepository.findTenantPopularQueries(eq(99L), eq(2L), isNull(), any(Pageable.class)))
                .thenReturn(List.of(p));

        List<PopularSearchDto> popular = service.getPopularSearches(99L, null, 10);

        assertThat(popular).hasSize(1);
        assertThat(popular.get(0).getQuery()).isEqualTo("Internal Systems");
        verify(popularSearchQueryRepository).findTenantPopularQueries(eq(99L), eq(2L), isNull(), any(Pageable.class));
    }

    @Test
    @DisplayName("getQuerySuggestions blends personal recent searches with popular queries and deduplicates")
    void getQuerySuggestionsBlendsAndDeduplicates() {
        // User has recent search: "Java Developer"
        RecentSearchHistory r = RecentSearchHistory.builder()
                .id(1L).userId(101L).query("Java Developer").category("JOBS").createdAt(LocalDateTime.now()).build();
        when(recentSearchHistoryRepository.findByUserIdAndQueryContainingIgnoreCaseOrderByCreatedAtDesc(
                eq(101L), eq("java"), any(Pageable.class)))
                .thenReturn(List.of(r));

        // Popular search has: "Java Developer" (duplicate) and "Java Spring Architect"
        PopularSearchQuery pDuplicate = PopularSearchQuery.builder()
                .id(1L).query("Java Developer").category("JOBS").searchCount(20L).uniqueUsersCount(5L).build();
        PopularSearchQuery pUnique = PopularSearchQuery.builder()
                .id(2L).query("Java Spring Architect").category("JOBS").searchCount(15L).uniqueUsersCount(4L).build();

        when(popularSearchQueryRepository.findPopularSuggestions(eq("java"), isNull(), eq(true), eq(2L), any(Pageable.class)))
                .thenReturn(List.of(pDuplicate, pUnique));

        QuerySuggestionsResponse response = service.getQuerySuggestions(101L, null, "java", null, 10);

        assertThat(response.getSuggestions()).hasSize(2);

        // 1. First suggestion is RECENT ("Java Developer") with higher score
        QuerySuggestionDto s1 = response.getSuggestions().get(0);
        assertThat(s1.getQuery()).isEqualTo("Java Developer");
        assertThat(s1.getSource()).isEqualTo("RECENT");

        // 2. Second suggestion is POPULAR ("Java Spring Architect")
        QuerySuggestionDto s2 = response.getSuggestions().get(1);
        assertThat(s2.getQuery()).isEqualTo("Java Spring Architect");
        assertThat(s2.getSource()).isEqualTo("POPULAR");
    }

    @Test
    @DisplayName("getQuerySuggestions returns empty response for short query (< minQueryLength)")
    void getQuerySuggestionsShortQueryReturnsEmpty() {
        QuerySuggestionsResponse response = service.getQuerySuggestions(101L, null, "j", null, 10);

        assertThat(response.getSuggestions()).isEmpty();
        assertThat(response.getTotalSuggestions()).isZero();
        verifyNoInteractions(recentSearchHistoryRepository, popularSearchQueryRepository);
    }

    @Test
    @DisplayName("getQuerySuggestions throws SearchRequestValidationException for queries exceeding maxQueryLength")
    void getQuerySuggestionsOversizedQueryThrowsValidation() {
        String longQuery = "j".repeat(101);

        assertThatThrownBy(() -> service.getQuerySuggestions(101L, null, longQuery, null, 10))
                .isInstanceOf(SearchRequestValidationException.class)
                .hasMessageContaining("Query length exceeds maximum allowed length");
    }

    @Test
    @DisplayName("pruneExpiredHistory invokes repository delete with cutoff time")
    void pruneExpiredHistoryInvokesRepositoryDelete() {
        int pruned = service.pruneExpiredHistory();

        assertThat(pruned).isEqualTo(1);
        verify(recentSearchHistoryRepository).deleteByCreatedAtBefore(any(LocalDateTime.class));
    }
}

