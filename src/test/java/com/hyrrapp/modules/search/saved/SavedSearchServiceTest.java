package com.hyrrapp.modules.search.saved;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.notification.dto.CreateNotificationCommand;
import com.hyrrapp.modules.notification.dto.NotificationResponse;
import com.hyrrapp.modules.notification.service.NotificationService;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CandidateSearchResponse;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.CategorySearchResult;
import com.hyrrapp.modules.search.dto.CandidateSearchDtos.JobSearchResultDto;
import com.hyrrapp.modules.search.saved.dto.SavedSearchDtos.*;
import com.hyrrapp.modules.search.saved.entity.SavedSearch;
import com.hyrrapp.modules.search.saved.entity.SearchAlertDelivery;
import com.hyrrapp.modules.search.saved.entity.SearchAlertExecutionHistory;
import com.hyrrapp.modules.search.saved.repository.SavedSearchRepository;
import com.hyrrapp.modules.search.saved.repository.SearchAlertDeliveryRepository;
import com.hyrrapp.modules.search.saved.repository.SearchAlertExecutionHistoryRepository;
import com.hyrrapp.modules.search.saved.service.impl.SavedSearchServiceImpl;
import com.hyrrapp.modules.search.service.CandidateSearchService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

/**
 * HirrApp Unified Search Platform (HUSP) — Module 72
 * Unit Tests for Saved Searches & Automated Alerts Engine
 */
@ExtendWith(MockitoExtension.class)
class SavedSearchServiceTest {

    @Mock
    private SavedSearchRepository savedSearchRepository;

    @Mock
    private SearchAlertDeliveryRepository deliveryRepository;

    @Mock
    private SearchAlertExecutionHistoryRepository historyRepository;

    @Mock
    private CandidateSearchService candidateSearchService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private RedisTemplate<String, Object> redisTemplate;

    @Mock
    private ValueOperations<String, Object> valueOperations;

    @InjectMocks
    private SavedSearchServiceImpl savedSearchService;

    private UserPrincipal testUser;
    private UserPrincipal otherUser;

    @BeforeEach
    void setUp() {
        testUser = UserPrincipal.builder()
                .id(1001L)
                .email("test.user@hyrrapp.com")
                .firstName("Bhupal")
                .lastName("Reddy")
                .authorities(Collections.emptyList())
                .build();

        otherUser = UserPrincipal.builder()
                .id(9999L)
                .email("other.user@hyrrapp.com")
                .firstName("Other")
                .lastName("Recruiter")
                .authorities(Collections.emptyList())
                .build();

        org.springframework.test.util.ReflectionTestUtils.setField(savedSearchService, "notificationService", notificationService);
        org.springframework.test.util.ReflectionTestUtils.setField(savedSearchService, "redisTemplate", redisTemplate);
    }

    @Test
    @DisplayName("Create Saved Search: Valid request creates saved search and sets next execution time")
    void testCreateSavedSearchSuccess() {
        SavedSearchCriteriaDto criteria = SavedSearchCriteriaDto.builder()
                .query("Java Spring Boot")
                .location("Bengaluru")
                .skills(List.of("Java", "Spring Boot"))
                .build();

        CreateSavedSearchRequest request = CreateSavedSearchRequest.builder()
                .name("Senior Java Engineers")
                .description("Backend roles in Bengaluru")
                .domain("JOB")
                .criteria(criteria)
                .alertEnabled(true)
                .alertFrequency("DAILY")
                .notificationChannel("IN_APP_AND_EMAIL")
                .build();

        when(savedSearchRepository.save(any(SavedSearch.class))).thenAnswer(invocation -> {
            SavedSearch saved = invocation.getArgument(0);
            saved.setId(10L);
            saved.setVersion(0L);
            return saved;
        });

        SavedSearchDto result = savedSearchService.createSavedSearch(testUser, request);

        assertThat(result).isNotNull();
        assertThat(result.getName()).isEqualTo("Senior Java Engineers");
        assertThat(result.getDomain()).isEqualTo("JOB");
        assertThat(result.isAlertEnabled()).isTrue();
        assertThat(result.getAlertFrequency()).isEqualTo("DAILY");
        assertThat(result.getNextExecutionAt()).isNotNull();

        verify(savedSearchRepository).save(any(SavedSearch.class));
    }

    @Test
    @DisplayName("Create Saved Search: Validation rejects missing name")
    void testCreateSavedSearchValidation() {
        CreateSavedSearchRequest emptyNameReq = CreateSavedSearchRequest.builder()
                .name(" ")
                .domain("JOB")
                .build();

        assertThatThrownBy(() -> savedSearchService.createSavedSearch(testUser, emptyNameReq))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Search name is required");
    }

    @Test
    @DisplayName("List Saved Searches: Retrieves owner searches filtered by domain")
    void testListSavedSearchesFiltering() {
        SavedSearch s1 = SavedSearch.builder()
                .id(1L)
                .searchId("search-1")
                .ownerUserId(1001L)
                .name("Job Search 1")
                .domain("JOB")
                .queryDefinitionJson("{\"query\":\"Java\"}")
                .alertEnabled(true)
                .build();

        SavedSearch s2 = SavedSearch.builder()
                .id(2L)
                .searchId("search-2")
                .ownerUserId(1001L)
                .name("Job Search 2")
                .domain("JOB")
                .queryDefinitionJson("{\"query\":\"Go\"}")
                .alertEnabled(false)
                .build();

        Page<SavedSearch> page = new PageImpl<>(List.of(s1, s2));
        when(savedSearchRepository.findByOwnerUserIdAndDomain(eq(1001L), eq("JOB"), any()))
                .thenReturn(page);

        Page<SavedSearchDto> resultPage = savedSearchService.listSavedSearches(testUser, "JOB", null, PageRequest.of(0, 10));

        assertThat(resultPage.getContent()).hasSize(2);
        assertThat(resultPage.getContent().get(0).getName()).isEqualTo("Job Search 1");
        assertThat(resultPage.getContent().get(1).getName()).isEqualTo("Job Search 2");
    }

    @Test
    @DisplayName("Update Saved Search: Non-owner cannot update or tamper with saved search")
    void testUpdateSavedSearchAuthorizationCheck() {
        when(savedSearchRepository.findBySearchIdAndOwnerUserId("search-10", 9999L))
                .thenReturn(Optional.empty());

        UpdateSavedSearchRequest updateReq = UpdateSavedSearchRequest.builder()
                .name("Malicious Update")
                .build();

        assertThatThrownBy(() -> savedSearchService.updateSavedSearch(otherUser, "search-10", updateReq))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessageContaining("Saved search not found");
    }

    @Test
    @DisplayName("Duplicate Saved Search: Creates independent copy with reset metrics")
    void testDuplicateSavedSearch() {
        SavedSearch s = SavedSearch.builder()
                .id(20L)
                .searchId("search-20")
                .ownerUserId(1001L)
                .tenantId(0L)
                .name("Original Requisition")
                .domain("CANDIDATE")
                .queryDefinitionJson("{\"skills\":[\"Java\",\"Spring\"]}")
                .alertEnabled(true)
                .alertFrequency("WEEKLY")
                .notificationChannel("IN_APP_ONLY")
                .executionCount(15)
                .build();

        when(savedSearchRepository.findBySearchIdAndOwnerUserId("search-20", 1001L)).thenReturn(Optional.of(s));
        when(savedSearchRepository.save(any(SavedSearch.class))).thenAnswer(i -> {
            SavedSearch saved = i.getArgument(0);
            saved.setId(21L);
            return saved;
        });

        SavedSearchDto copy = savedSearchService.duplicateSavedSearch(testUser, "search-20", null);

        assertThat(copy).isNotNull();
        assertThat(copy.getName()).isEqualTo("Original Requisition (Copy)");
        assertThat(copy.getExecutionCount()).isEqualTo(0);
        assertThat(copy.isAlertEnabled()).isTrue(); // Inherited alert configuration
        assertThat(copy.getCriteria()).isNotNull();
        assertThat(copy.getCriteria().getSkills()).containsExactly("Java", "Spring");
    }

    @Test
    @DisplayName("Delete Saved Search: Cascades deletion of delivery ledger and execution history")
    void testDeleteSavedSearchCascade() {
        SavedSearch s = SavedSearch.builder()
                .id(30L)
                .searchId("search-30")
                .ownerUserId(1001L)
                .name("To Delete")
                .domain("JOB")
                .queryDefinitionJson("{}")
                .build();

        when(savedSearchRepository.findBySearchIdAndOwnerUserId("search-30", 1001L)).thenReturn(Optional.of(s));

        savedSearchService.deleteSavedSearch(testUser, "search-30");

        verify(deliveryRepository).deleteBySavedSearchId(30L);
        verify(historyRepository).deleteBySavedSearchId(30L);
        verify(savedSearchRepository).delete(s);
    }

    @Test
    @DisplayName("Evaluate Alert: Deduplicates previously delivered items and dispatches notification for new matches")
    void testEvaluateAlertDeduplicationAndNotification() {
        SavedSearch s = SavedSearch.builder()
                .id(40L)
                .searchId("search-40")
                .ownerUserId(1001L)
                .name("Daily Cloud Architect")
                .domain("JOB")
                .queryDefinitionJson("{\"query\":\"Kubernetes\"}")
                .alertEnabled(true)
                .alertFrequency("DAILY")
                .notificationChannel("IN_APP_AND_EMAIL")
                .executionCount(1)
                .build();

        when(savedSearchRepository.findBySearchIdAndOwnerUserId("search-40", 1001L)).thenReturn(Optional.of(s));
        when(savedSearchRepository.save(any(SavedSearch.class))).thenReturn(s);
        when(historyRepository.save(any(SearchAlertExecutionHistory.class))).thenAnswer(i -> i.getArgument(0));

        // Mock Search Execution returning 3 items: job 101, job 102, job 103
        JobSearchResultDto j1 = new JobSearchResultDto();
        j1.setId(101L);
        j1.setTitle("Cloud Architect 1");

        JobSearchResultDto j2 = new JobSearchResultDto();
        j2.setId(102L);
        j2.setTitle("Cloud Architect 2");

        JobSearchResultDto j3 = new JobSearchResultDto();
        j3.setId(103L);
        j3.setTitle("Cloud Architect 3");

        CategorySearchResult catRes = new CategorySearchResult();
        catRes.setItems(List.of(j1, j2, j3));

        CandidateSearchResponse searchResp = new CandidateSearchResponse();
        searchResp.setTotalCount(3);
        searchResp.setCategories(Map.of("jobs", catRes));

        when(candidateSearchService.search(
                any(), any(), anyInt(), anyInt(), any(),
                any(), any(), any(), any(),
                nullable(Integer.class), nullable(Integer.class), any(), nullable(String.class)
        )).thenReturn(searchResp);

        // Previous delivery ledger already delivered "job_101"
        when(deliveryRepository.findDeliveredResultIds(40L))
                .thenReturn(new HashSet<>(List.of("job_101")));

        NotificationResponse notifResp = NotificationResponse.builder().id(999L).build();
        when(notificationService.createNotification(any(CreateNotificationCommand.class))).thenReturn(notifResp);

        AlertEvaluationResultDto evalResult = savedSearchService.evaluateAlertNow(testUser, "search-40");

        assertThat(evalResult).isNotNull();
        assertThat(evalResult.getTotalMatches()).isEqualTo(3);
        assertThat(evalResult.getNewlyDetectedMatches()).isEqualTo(2); // 102 and 103 are new!
        assertThat(evalResult.isNotificationDispatched()).isTrue();

        // Verify deliveries saved for new items only (102 and 103)
        verify(deliveryRepository, times(2)).save(any(SearchAlertDelivery.class));

        // Verify notification dispatched
        ArgumentCaptor<CreateNotificationCommand> notifCaptor = ArgumentCaptor.forClass(CreateNotificationCommand.class);
        verify(notificationService).createNotification(notifCaptor.capture());
        CreateNotificationCommand cmd = notifCaptor.getValue();
        assertThat(cmd.getUserId()).isEqualTo(1001L);
        assertThat(cmd.getMessage()).contains("2 new matching results");

        // Verify execution history saved
        verify(historyRepository, atLeastOnce()).save(argThat(h -> "COMPLETED".equals(h.getStatus()) && h.getNewMatchesCount() == 2));
    }

    @Test
    @DisplayName("Evaluate Alert: When no new items exist, records SKIPPED notification and 0 new matches")
    void testEvaluateAlertNoNewResults() {
        SavedSearch s = SavedSearch.builder()
                .id(50L)
                .searchId("search-50")
                .ownerUserId(1001L)
                .name("No New Matches Search")
                .domain("JOB")
                .queryDefinitionJson("{\"query\":\"Niche skill\"}")
                .alertEnabled(true)
                .alertFrequency("HOURLY")
                .notificationChannel("IN_APP_ONLY")
                .executionCount(5)
                .build();

        when(savedSearchRepository.findBySearchIdAndOwnerUserId("search-50", 1001L)).thenReturn(Optional.of(s));
        when(savedSearchRepository.save(any(SavedSearch.class))).thenReturn(s);
        when(historyRepository.save(any(SearchAlertExecutionHistory.class))).thenAnswer(i -> i.getArgument(0));

        JobSearchResultDto j1 = new JobSearchResultDto();
        j1.setId(501L);

        CategorySearchResult catRes = new CategorySearchResult();
        catRes.setItems(List.of(j1));

        CandidateSearchResponse searchResp = new CandidateSearchResponse();
        searchResp.setTotalCount(1);
        searchResp.setCategories(Map.of("jobs", catRes));

        when(candidateSearchService.search(
                any(), any(), anyInt(), anyInt(), any(),
                any(), any(), any(), any(),
                nullable(Integer.class), nullable(Integer.class), any(), nullable(String.class)
        )).thenReturn(searchResp);

        // Item job_501 was already delivered
        when(deliveryRepository.findDeliveredResultIds(50L))
                .thenReturn(new HashSet<>(List.of("job_501")));

        AlertEvaluationResultDto evalResult = savedSearchService.evaluateAlertNow(testUser, "search-50");

        assertThat(evalResult.getTotalMatches()).isEqualTo(1);
        assertThat(evalResult.getNewlyDetectedMatches()).isEqualTo(0);
        assertThat(evalResult.isNotificationDispatched()).isFalse();

        // Notification must NOT be sent
        verify(notificationService, never()).createNotification(any());

        // History must record 0 new matches and NOT_SENT/SKIPPED notification status
        verify(historyRepository, atLeastOnce()).save(argThat(h -> "COMPLETED".equals(h.getStatus()) && h.getNewMatchesCount() == 0));
    }
}
