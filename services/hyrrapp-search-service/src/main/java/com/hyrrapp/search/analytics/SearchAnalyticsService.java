package com.hyrrapp.search.analytics;

import com.hyrrapp.search.security.SearchPrincipal;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Service orchestrating privacy-aware search analytics, interaction tracking,
 * and explicit quality feedback collection for HUSP (Module 56).
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class SearchAnalyticsService {

    private final SearchAnalyticsEventRepository analyticsEventRepository;
    private final SearchFeedbackRepository feedbackRepository;
    private final AtomicLong feedbackSequence = new AtomicLong(1000);

    /**
     * Non-disruptive recording of an anonymized search interaction event.
     * Guarantees that analytics failures never impact the user's search experience.
     */
    @Transactional
    public SearchAnalyticsEvent recordInteraction(SearchPrincipal principal, RecordSearchInteractionRequest request) {
        if (request == null) {
            return null;
        }

        try {
            Long tenantId = principal != null ? principal.getCompanyId() : null;
            String roleCategory = principal != null && principal.getRole() != null ? principal.getRole() : "ANONYMOUS";
            String domain = request.getDomain() != null ? request.getDomain().toLowerCase(Locale.ROOT) : "all";
            SearchAnalyticsEventType eventType = request.getEventType() != null ? request.getEventType() : SearchAnalyticsEventType.SEARCH_PERFORMED;

            SearchAnalyticsEvent event = SearchAnalyticsEvent.builder()
                    .eventId(UUID.randomUUID().toString())
                    .eventType(eventType)
                    .domain(domain)
                    .tenantId(tenantId)
                    .roleCategory(roleCategory)
                    .sessionRef(request.getSessionRef() != null ? maskSession(request.getSessionRef()) : null)
                    .resultCount(request.getResultCount() != null ? Math.max(0, request.getResultCount()) : 0)
                    .latencyMs(request.getLatencyMs() != null ? Math.max(0, request.getLatencyMs()) : 0L)
                    .appliedFilterCount(request.getAppliedFilterCount() != null ? Math.max(0, request.getAppliedFilterCount()) : 0)
                    .isZeroResult(Boolean.TRUE.equals(request.getIsZeroResult()) || (request.getResultCount() != null && request.getResultCount() == 0))
                    .isRefinement(Boolean.TRUE.equals(request.getIsRefinement()))
                    .createdAt(LocalDateTime.now())
                    .build();

            return analyticsEventRepository.save(event);
        } catch (Exception ex) {
            log.warn("Search analytics event recording suppressed failure: {}", ex.getMessage());
            return null;
        }
    }

    /**
     * Submits explicit search quality feedback.
     */
    @Transactional
    public SearchFeedback submitFeedback(SearchPrincipal principal, SubmitSearchFeedbackRequest request) {
        if (request == null || request.getCategory() == null) {
            throw new IllegalArgumentException("Feedback category is required.");
        }

        Long tenantId = principal != null ? principal.getCompanyId() : null;
        Long userId = principal != null ? principal.getId() : null;
        String roleCategory = principal != null && principal.getRole() != null ? principal.getRole() : "ANONYMOUS";
        String domain = request.getDomain() != null ? request.getDomain().toLowerCase(Locale.ROOT) : "all";

        Integer rating = request.getRatingScore();
        if (rating != null) {
            rating = Math.max(1, Math.min(5, rating));
        }

        String feedbackId = "FB-" + LocalDateTime.now().getYear() + "-" + feedbackSequence.incrementAndGet();

        SearchFeedback feedback = SearchFeedback.builder()
                .feedbackId(feedbackId)
                .tenantId(tenantId)
                .userId(userId)
                .roleCategory(roleCategory)
                .domain(domain)
                .category(request.getCategory())
                .sessionRef(request.getSessionRef() != null ? maskSession(request.getSessionRef()) : null)
                .searchRequestId(request.getSearchRequestId())
                .ratingScore(rating)
                .createdAt(LocalDateTime.now())
                .build();

        SearchFeedback saved = feedbackRepository.save(feedback);
        log.info("Search feedback recorded: [{}] category: {} domain: {}", feedbackId, saved.getCategory(), saved.getDomain());
        return saved;
    }

    /**
     * Generates a tenant-scoped search effectiveness and analytics summary report.
     * Enforces strict multi-tenant boundary checks.
     */
    @Transactional(readOnly = true)
    public SearchAnalyticsSummaryReport getTenantSummaryReport(SearchPrincipal principal, Long requestedTenantId) {
        Long authenticatedTenantId = principal != null ? principal.getCompanyId() : null;
        boolean isPlatformAdmin = principal != null && (
                "ADMIN".equalsIgnoreCase(principal.getRole()) ||
                "SUPERADMIN".equalsIgnoreCase(principal.getRole()) ||
                "SUPER_ADMIN".equalsIgnoreCase(principal.getRole()));

        Long targetTenantId;
        if (isPlatformAdmin) {
            targetTenantId = requestedTenantId != null ? requestedTenantId : authenticatedTenantId;
        } else {
            if (requestedTenantId != null && !requestedTenantId.equals(authenticatedTenantId)) {
                throw new AccessDeniedException("Access denied: client cannot view analytics for another tenant.");
            }
            targetTenantId = authenticatedTenantId;
        }

        List<SearchAnalyticsEvent> events = targetTenantId != null
                ? analyticsEventRepository.findByTenantId(targetTenantId)
                : analyticsEventRepository.findAll();

        List<SearchFeedback> feedbacks = targetTenantId != null
                ? feedbackRepository.findByTenantId(targetTenantId)
                : feedbackRepository.findAll();

        long total = events.size();
        long zeroResults = events.stream().filter(e -> Boolean.TRUE.equals(e.getIsZeroResult())).count();
        long refinements = events.stream().filter(e -> Boolean.TRUE.equals(e.getIsRefinement())).count();
        long selections = events.stream().filter(e -> e.getEventType() == SearchAnalyticsEventType.SEARCH_RESULT_SELECTED).count();

        double zeroResultRate = total > 0 ? ((double) zeroResults / total) * 100.0 : 0.0;
        double refinementRate = total > 0 ? ((double) refinements / total) * 100.0 : 0.0;
        double interactionRate = total > 0 ? ((double) selections / total) * 100.0 : 0.0;

        double avgLatency = events.stream()
                .mapToLong(e -> e.getLatencyMs() != null ? e.getLatencyMs() : 0L)
                .average()
                .orElse(0.0);

        Map<String, Long> byDomain = new LinkedHashMap<>();
        Map<String, Long> byRole = new LinkedHashMap<>();
        for (SearchAnalyticsEvent e : events) {
            byDomain.put(e.getDomain(), byDomain.getOrDefault(e.getDomain(), 0L) + 1);
            byRole.put(e.getRoleCategory(), byRole.getOrDefault(e.getRoleCategory(), 0L) + 1);
        }

        Map<SearchFeedbackCategory, Long> feedbackDist = new EnumMap<>(SearchFeedbackCategory.class);
        for (SearchFeedback f : feedbacks) {
            feedbackDist.put(f.getCategory(), feedbackDist.getOrDefault(f.getCategory(), 0L) + 1);
        }

        return SearchAnalyticsSummaryReport.builder()
                .tenantId(targetTenantId)
                .reportGeneratedAt(LocalDateTime.now())
                .totalSearches(total)
                .zeroResultCount(zeroResults)
                .zeroResultRate(zeroResultRate)
                .refinementCount(refinements)
                .refinementRate(refinementRate)
                .resultInteractionCount(selections)
                .interactionRate(interactionRate)
                .averageLatencyMs(avgLatency)
                .searchesByDomain(byDomain)
                .searchesByRole(byRole)
                .feedbackDistribution(feedbackDist)
                .privacyNotice("This report contains strictly aggregated telemetry. Zero raw query text, candidate personal details, or resumes are retained.")
                .build();
    }

    /**
     * Purges tenant analytics and feedback data in compliance with GDPR and tenant isolation policies.
     */
    @Transactional
    public void purgeTenantAnalytics(Long tenantId) {
        if (tenantId != null) {
            analyticsEventRepository.deleteByTenantId(tenantId);
            feedbackRepository.deleteByTenantId(tenantId);
            log.info("Purged search analytics and feedback records for tenantId: {}", tenantId);
        }
    }

    /**
     * Cleans up analytics and feedback records exceeding the maximum retention window.
     */
    @Transactional
    public void cleanupOldAnalytics(int retentionDays) {
        LocalDateTime cutoff = LocalDateTime.now().minusDays(Math.max(1, retentionDays));
        analyticsEventRepository.deleteByCreatedAtBefore(cutoff);
        feedbackRepository.deleteByCreatedAtBefore(cutoff);
        log.info("Cleaned up search analytics and feedback records older than: {}", cutoff);
    }

    private String maskSession(String sessionRef) {
        if (sessionRef == null || sessionRef.length() <= 8) {
            return "sess-anon";
        }
        return "sess-" + Integer.toHexString(sessionRef.hashCode());
    }
}

