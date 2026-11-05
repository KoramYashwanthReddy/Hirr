package com.hyrrapp.search.analytics;

import com.hyrrapp.common.api.ApiResponse;
import com.hyrrapp.search.security.SearchPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Comprehensive test suite verifying HUSP Module 56:
 * Search Analytics and Privacy-Aware Feedback.
 */
@ExtendWith(MockitoExtension.class)
class SearchAnalyticsAndFeedbackTest {

    @Mock
    private SearchAnalyticsEventRepository analyticsEventRepository;

    @Mock
    private SearchFeedbackRepository feedbackRepository;

    private SearchAnalyticsService analyticsService;
    private SearchAnalyticsController controller;

    @BeforeEach
    void setUp() {
        analyticsService = new SearchAnalyticsService(analyticsEventRepository, feedbackRepository);
        controller = new SearchAnalyticsController(analyticsService);
    }

    @Test
    @DisplayName("TC-56-01: Anonymized Search Interaction Recording (Zero PII)")
    void testAnonymizedInteractionRecording() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);
        RecordSearchInteractionRequest request = RecordSearchInteractionRequest.builder()
                .eventType(SearchAnalyticsEventType.SEARCH_PERFORMED)
                .domain("job")
                .sessionRef("session-xyz-12345678")
                .resultCount(25)
                .latencyMs(35L)
                .appliedFilterCount(2)
                .isZeroResult(false)
                .isRefinement(false)
                .build();

        when(analyticsEventRepository.save(any(SearchAnalyticsEvent.class))).thenAnswer(i -> i.getArgument(0));

        SearchAnalyticsEvent saved = analyticsService.recordInteraction(principal, request);

        assertThat(saved).isNotNull();
        assertThat(saved.getTenantId()).isEqualTo(10L);
        assertThat(saved.getRoleCategory()).isEqualTo("RECRUITER");
        assertThat(saved.getDomain()).isEqualTo("job");
        assertThat(saved.getResultCount()).isEqualTo(25);
        assertThat(saved.getLatencyMs()).isEqualTo(35L);
        assertThat(saved.getSessionRef()).startsWith("sess-");
        // Verify no raw query text stored
        assertThat(saved.toString()).doesNotContain("query");
    }

    @Test
    @DisplayName("TC-56-02: Zero-Result Search Rate Metric Calculation")
    void testZeroResultRateCalculation() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);

        List<SearchAnalyticsEvent> mockEvents = List.of(
                SearchAnalyticsEvent.builder().tenantId(10L).domain("job").roleCategory("RECRUITER").isZeroResult(true).eventType(SearchAnalyticsEventType.SEARCH_PERFORMED).latencyMs(40L).build(),
                SearchAnalyticsEvent.builder().tenantId(10L).domain("job").roleCategory("RECRUITER").isZeroResult(false).eventType(SearchAnalyticsEventType.SEARCH_PERFORMED).latencyMs(40L).build(),
                SearchAnalyticsEvent.builder().tenantId(10L).domain("job").roleCategory("RECRUITER").isZeroResult(false).eventType(SearchAnalyticsEventType.SEARCH_PERFORMED).latencyMs(40L).build(),
                SearchAnalyticsEvent.builder().tenantId(10L).domain("job").roleCategory("RECRUITER").isZeroResult(false).eventType(SearchAnalyticsEventType.SEARCH_PERFORMED).latencyMs(40L).build()
        );

        when(analyticsEventRepository.findByTenantId(10L)).thenReturn(mockEvents);
        when(feedbackRepository.findByTenantId(10L)).thenReturn(List.of());

        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(principal, 10L);

        assertThat(report.getTotalSearches()).isEqualTo(4L);
        assertThat(report.getZeroResultCount()).isEqualTo(1L);
        assertThat(report.getZeroResultRate()).isEqualTo(25.0);
    }

    @Test
    @DisplayName("TC-56-03: Search Refinement Tracking & Metrics")
    void testSearchRefinementTracking() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);

        List<SearchAnalyticsEvent> mockEvents = List.of(
                SearchAnalyticsEvent.builder().tenantId(10L).domain("candidate").roleCategory("RECRUITER").isRefinement(true).eventType(SearchAnalyticsEventType.SEARCH_REFINED).latencyMs(50L).build(),
                SearchAnalyticsEvent.builder().tenantId(10L).domain("candidate").roleCategory("RECRUITER").isRefinement(false).eventType(SearchAnalyticsEventType.SEARCH_PERFORMED).latencyMs(50L).build()
        );

        when(analyticsEventRepository.findByTenantId(10L)).thenReturn(mockEvents);
        when(feedbackRepository.findByTenantId(10L)).thenReturn(List.of());

        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(principal, 10L);

        assertThat(report.getTotalSearches()).isEqualTo(2L);
        assertThat(report.getRefinementCount()).isEqualTo(1L);
        assertThat(report.getRefinementRate()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("TC-56-04: Search Result Selection & Interaction Rate")
    void testSearchResultSelectionRate() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);

        List<SearchAnalyticsEvent> mockEvents = List.of(
                SearchAnalyticsEvent.builder().tenantId(10L).domain("job").roleCategory("RECRUITER").eventType(SearchAnalyticsEventType.SEARCH_PERFORMED).latencyMs(30L).build(),
                SearchAnalyticsEvent.builder().tenantId(10L).domain("job").roleCategory("RECRUITER").eventType(SearchAnalyticsEventType.SEARCH_RESULT_SELECTED).latencyMs(10L).build()
        );

        when(analyticsEventRepository.findByTenantId(10L)).thenReturn(mockEvents);
        when(feedbackRepository.findByTenantId(10L)).thenReturn(List.of());

        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(principal, 10L);

        assertThat(report.getResultInteractionCount()).isEqualTo(1L);
        assertThat(report.getInteractionRate()).isEqualTo(50.0);
    }

    @Test
    @DisplayName("TC-56-05: Explicit Feedback Collection with Category Bounds")
    void testExplicitFeedbackCollection() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);
        SubmitSearchFeedbackRequest request = SubmitSearchFeedbackRequest.builder()
                .domain("candidate")
                .category(SearchFeedbackCategory.RELEVANT_RESULTS)
                .searchRequestId("req-998877")
                .sessionRef("sess-abc-12345678")
                .ratingScore(5)
                .build();

        when(feedbackRepository.save(any(SearchFeedback.class))).thenAnswer(i -> i.getArgument(0));

        SearchFeedback feedback = analyticsService.submitFeedback(principal, request);

        assertThat(feedback).isNotNull();
        assertThat(feedback.getTenantId()).isEqualTo(10L);
        assertThat(feedback.getUserId()).isEqualTo(101L);
        assertThat(feedback.getCategory()).isEqualTo(SearchFeedbackCategory.RELEVANT_RESULTS);
        assertThat(feedback.getRatingScore()).isEqualTo(5);
        assertThat(feedback.getFeedbackId()).startsWith("FB-");
    }

    @Test
    @DisplayName("TC-56-06: Analytics Failure Non-Disruption Invariant")
    void testAnalyticsFailureNonDisruption() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);
        RecordSearchInteractionRequest request = RecordSearchInteractionRequest.builder()
                .domain("job")
                .resultCount(10)
                .build();

        // Simulate unexpected database failure during analytics write
        when(analyticsEventRepository.save(any(SearchAnalyticsEvent.class))).thenThrow(new RuntimeException("DB Connection Timeout"));

        // Must not throw an exception; must catch and return null gracefully
        SearchAnalyticsEvent event = analyticsService.recordInteraction(principal, request);
        assertThat(event).isNull();
    }

    @Test
    @DisplayName("TC-56-07: Multi-Tenant Isolation Enforcement on Summary Reports")
    void testMultiTenantIsolationOnSummary() {
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);

        when(analyticsEventRepository.findByTenantId(10L)).thenReturn(List.of());
        when(feedbackRepository.findByTenantId(10L)).thenReturn(List.of());

        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(principal, 10L);
        assertThat(report.getTenantId()).isEqualTo(10L);
    }

    @Test
    @DisplayName("TC-56-08: Cross-Tenant Access Rejection with AccessDeniedException")
    void testCrossTenantAccessRejection() {
        // Authenticated as Tenant 10, attempts to request Tenant 20
        SearchPrincipal principal = SearchPrincipal.of(101L, "recruiter@acme.com", "RECRUITER", 10L);

        assertThatThrownBy(() -> analyticsService.getTenantSummaryReport(principal, 20L))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessageContaining("cannot view analytics for another tenant");
    }

    @Test
    @DisplayName("TC-56-09: Platform Admin Aggregated Analytics Access")
    void testPlatformAdminAccess() {
        // Platform Admin can request null or any tenant ID
        SearchPrincipal adminPrincipal = SearchPrincipal.of(1L, "admin@hyrrapp.com", "ADMIN", null);

        when(analyticsEventRepository.findAll()).thenReturn(List.of());
        when(feedbackRepository.findAll()).thenReturn(List.of());

        SearchAnalyticsSummaryReport report = analyticsService.getTenantSummaryReport(adminPrincipal, null);
        assertThat(report).isNotNull();
    }

    @Test
    @DisplayName("TC-56-10: Tenant Analytics Deletion & GDPR Purge")
    void testTenantAnalyticsPurge() {
        analyticsService.purgeTenantAnalytics(10L);

        verify(analyticsEventRepository, times(1)).deleteByTenantId(10L);
        verify(feedbackRepository, times(1)).deleteByTenantId(10L);
    }

    @Test
    @DisplayName("TC-56-11: Data Retention Cleanup")
    void testDataRetentionCleanup() {
        analyticsService.cleanupOldAnalytics(90);

        ArgumentCaptor<LocalDateTime> captor = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(analyticsEventRepository, times(1)).deleteByCreatedAtBefore(captor.capture());
        verify(feedbackRepository, times(1)).deleteByCreatedAtBefore(any(LocalDateTime.class));

        assertThat(captor.getValue()).isBefore(LocalDateTime.now().minusDays(89));
    }

    @Test
    @DisplayName("TC-56-12: Zero Sensitive PII in Analytics & Feedback Models")
    void testZeroSensitivePii() {
        SearchAnalyticsEvent event = SearchAnalyticsEvent.builder()
                .eventId("evt-001")
                .eventType(SearchAnalyticsEventType.SEARCH_PERFORMED)
                .domain("candidate")
                .tenantId(42L)
                .roleCategory("RECRUITER")
                .resultCount(10)
                .latencyMs(25L)
                .createdAt(LocalDateTime.now())
                .build();

        SearchFeedback feedback = SearchFeedback.builder()
                .feedbackId("FB-2026-1001")
                .tenantId(42L)
                .category(SearchFeedbackCategory.NO_USEFUL_RESULTS)
                .domain("job")
                .createdAt(LocalDateTime.now())
                .build();

        String eventStr = event.toString();
        String feedbackStr = feedback.toString();

        // Enforce zero personal data, zero candidate names, zero email, zero raw query text
        assertThat(eventStr).doesNotContain("@");
        assertThat(eventStr).doesNotContain("candidateName");
        assertThat(eventStr).doesNotContain("resume");
        assertThat(feedbackStr).doesNotContain("@");
        assertThat(feedbackStr).doesNotContain("freeText");
    }
}

