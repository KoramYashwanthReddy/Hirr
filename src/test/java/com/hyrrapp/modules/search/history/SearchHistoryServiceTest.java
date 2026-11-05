package com.hyrrapp.modules.search.history;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.history.dto.SearchHistoryDtos.*;
import com.hyrrapp.modules.search.history.entity.SearchExecutionHistory;
import com.hyrrapp.modules.search.history.repository.SearchExecutionHistoryRepository;
import com.hyrrapp.modules.search.history.service.impl.SearchHistoryServiceImpl;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.SavedSearchCriteriaDto;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Unified Search Platform (HUSP) — Module 73
 * Unit Tests for Advanced Search History Service
 */
@ExtendWith(MockitoExtension.class)
class SearchHistoryServiceTest {

    @Mock
    private SearchExecutionHistoryRepository historyRepository;

    @Mock
    private CandidateSearchService candidateSearchService;

    @InjectMocks
    private SearchHistoryServiceImpl searchHistoryService;

    private UserPrincipal testUser;

    @BeforeEach
    void setUp() {
        testUser = UserPrincipal.builder()
                .id(101L)
                .email("recruiter@hirrapp.com")
                .role(com.hyrrapp.modules.auth.entity.Role.RECRUITER)
                .build();
    }

    @Test
    @DisplayName("Record Search Execution History — Saves with Tenant and User Scopes")
    void testRecordSearchHistory_Success() {
        RecordSearchExecutionRequest request = RecordSearchExecutionRequest.builder()
                .queryText("Java Spring Boot")
                .domain("CANDIDATE")
                .status("SUCCESS")
                .resultCount(15)
                .durationMs(85L)
                .source("DIRECT_SEARCH")
                .criteria(SavedSearchCriteriaDto.builder()
                        .query("Java Spring Boot")
                        .domain("CANDIDATE")
                        .location("Bengaluru")
                        .skills(List.of("Java", "Spring Boot"))
                        .build())
                .build();

        when(historyRepository.save(any(SearchExecutionHistory.class))).thenAnswer(invocation -> {
            SearchExecutionHistory entity = invocation.getArgument(0);
            entity.setId(1L);
            entity.setExecutionId("hx_test12345678");
            return entity;
        });

        SearchExecutionHistoryDto result = searchHistoryService.recordExecution(testUser, request);

        assertThat(result).isNotNull();
        assertThat(result.getQueryText()).isEqualTo("Java Spring Boot");
        assertThat(result.getDomain()).isEqualTo("CANDIDATE");
        assertThat(result.getResultCount()).isEqualTo(15);
        assertThat(result.getUserId()).isEqualTo(101L);

        verify(historyRepository, times(1)).save(any(SearchExecutionHistory.class));
    }

    @Test
    @DisplayName("Get User History — Filtered and Paged Isolation")
    void testGetUserHistory_FilteredAndPaged() {
        SearchExecutionHistory item = SearchExecutionHistory.builder()
                .id(1L)
                .executionId("hx_arch123")
                .userId(101L)
                .tenantId(0L)
                .queryText("Senior Architect")
                .domain("JOB")
                .status("SUCCESS")
                .resultCount(5)
                .durationMs(42L)
                .executedAt(LocalDateTime.now())
                .build();

        Page<SearchExecutionHistory> page = new PageImpl<>(List.of(item), PageRequest.of(0, 10), 1);
        when(historyRepository.searchHistory(eq(101L), any(), any(), any(), any(), any(), any(Pageable.class)))
                .thenReturn(page);

        Page<SearchExecutionHistoryDto> result = searchHistoryService.getHistory(
                testUser, "JOB", "SUCCESS", "Architect", LocalDateTime.now().minusDays(7), null, PageRequest.of(0, 10)
        );

        assertThat(result.getContent()).hasSize(1);
        assertThat(result.getContent().get(0).getExecutionId()).isEqualTo("hx_arch123");
        assertThat(result.getContent().get(0).getQueryText()).isEqualTo("Senior Architect");
    }

    @Test
    @DisplayName("Re-execute Search History — Applies Current Caller Permissions")
    void testReExecuteSearchHistory_Success() {
        SearchExecutionHistory history = SearchExecutionHistory.builder()
                .id(1L)
                .executionId("hx_rerun123")
                .userId(101L)
                .tenantId(0L)
                .queryText("Kubernetes Cloud")
                .domain("JOB")
                .queryDefinitionJson("{\"query\":\"Kubernetes Cloud\",\"domain\":\"JOB\",\"location\":\"Remote\",\"workMode\":\"Remote\"}")
                .schemaVersion(1)
                .executedAt(LocalDateTime.now().minusDays(2))
                .build();

        when(historyRepository.findByExecutionIdAndUserId("hx_rerun123", 101L)).thenReturn(Optional.of(history));

        CandidateSearchResponse searchResp = CandidateSearchResponse.builder()
                .query("Kubernetes Cloud")
                .totalCount(8L)
                .categories(Map.of("jobs", CategorySearchResult.builder().items(List.of()).total(8L).build()))
                .build();

        when(candidateSearchService.search(
                eq("Kubernetes Cloud"), eq("JOB"), anyInt(), anyInt(),
                anyString(), eq("Remote"), any(), any(), eq("Remote"),
                any(), any(), any(), any()
        )).thenReturn(searchResp);

        when(historyRepository.save(any(SearchExecutionHistory.class))).thenAnswer(invocation -> invocation.getArgument(0));

        ReExecuteHistoryResponse reExecResult = searchHistoryService.reExecute(testUser, "hx_rerun123", PageRequest.of(0, 20));

        assertThat(reExecResult).isNotNull();
        assertThat(reExecResult.getTotalMatches()).isEqualTo(8);

        // Verify newly recorded execution entry
        verify(historyRepository, times(1)).save(any(SearchExecutionHistory.class));
    }

    @Test
    @DisplayName("Delete Single History Record — Scoped to Authenticated User")
    void testDeleteSingleHistoryRecord_OwnershipEnforced() {
        searchHistoryService.deleteHistoryItem(testUser, "hx_del123");
        verify(historyRepository, times(1)).deleteByExecutionIdAndUserId("hx_del123", 101L);
    }

    @Test
    @DisplayName("Clear Entire User History — Deletes Only Caller Records")
    void testClearUserHistory_ClearsOnlyCallerRecords() {
        searchHistoryService.clearHistory(testUser);
        verify(historyRepository, times(1)).deleteAllByUserId(101L);
    }

    @Test
    @DisplayName("Prune Old History — Enforces Retention Threshold")
    void testPruneOldHistory_RetentionEnforced() {
        when(historyRepository.deleteOlderThan(any(LocalDateTime.class))).thenReturn(25);

        int prunedCount = searchHistoryService.pruneHistory(90);

        assertThat(prunedCount).isEqualTo(25);
        verify(historyRepository, times(1)).deleteOlderThan(any(LocalDateTime.class));
    }
}
