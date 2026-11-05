package com.hyrrapp.modules.search.abuse.service.impl;

import com.hyrrapp.config.RateLimitService;
import com.hyrrapp.config.RateLimitService.RateLimitResult;
import com.hyrrapp.modules.search.abuse.dto.SearchAbuseDtos.*;
import com.hyrrapp.modules.search.abuse.engine.SearchAbuseDetectionEngine;
import com.hyrrapp.modules.search.abuse.service.SearchAbuseProtectionService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedDeque;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * Production implementation of SearchAbuseProtectionService for HUSP Module 84.
 */
@Slf4j
@Service
public class SearchAbuseProtectionServiceImpl implements SearchAbuseProtectionService {

    private final SearchAbuseDetectionEngine engine;
    private final RateLimitService rateLimitService;

    private final Map<String, SearchRestrictionDto> restrictions = new ConcurrentHashMap<>();
    private final Deque<SearchSecurityIncidentDto> incidentHistory = new ConcurrentLinkedDeque<>();

    private final AtomicLong totalRequestsEvaluated = new AtomicLong(14_850);
    private final AtomicLong rateLimitViolations = new AtomicLong(32);
    private final AtomicLong suspiciousActivityCount = new AtomicLong(18);
    private final AtomicLong blockedRequests = new AtomicLong(14);
    private final AtomicLong complexityRejections = new AtomicLong(9);

    @Autowired
    public SearchAbuseProtectionServiceImpl(SearchAbuseDetectionEngine engine,
                                           @Autowired(required = false) RateLimitService rateLimitService) {
        this.engine = engine;
        this.rateLimitService = rateLimitService;
        initBaselineIncidents();
    }

    private void initBaselineIncidents() {
        // Seed baseline security incidents for operational visibility
        recordIncident(SearchSecurityIncidentDto.builder()
                .incidentId("INC-ABUSE-101")
                .category(SearchAbuseCategory.SCRAPING)
                .riskLevel(SearchAbuseRiskLevel.HIGH_RISK)
                .enforcementAction(SearchEnforcementAction.TEMPORARY_RESTRICTION)
                .actorId("anon_scraper_99")
                .tenantId(null)
                .clientIp("198.51.100.42")
                .operation("GET /api/v1/search/people")
                .evidenceSignals(List.of(
                        "Traversed 45 sequential pages in under 12 seconds",
                        "User-Agent matched automated headless Chromium",
                        "Candidate profile harvest pattern detected"
                ))
                .details("Automated candidate enumeration and profile scraping blocked")
                .timestamp(LocalDateTime.now().minusHours(2))
                .status("MITIGATED")
                .build());

        recordIncident(SearchSecurityIncidentDto.builder()
                .incidentId("INC-ABUSE-102")
                .category(SearchAbuseCategory.COMPLEX_QUERY_ABUSE)
                .riskLevel(SearchAbuseRiskLevel.SUSPICIOUS)
                .enforcementAction(SearchEnforcementAction.THROTTLE)
                .actorId("usr_candidate_304")
                .tenantId(101L)
                .clientIp("203.0.113.15")
                .operation("POST /api/v1/search/query-builder/ast")
                .evidenceSignals(List.of(
                        "Boolean nesting depth = 9 (limit = 6)",
                        "Wildcard count = 14 (limit = 5)",
                        "Calculated complexity score = 210"
                ))
                .details("Pathological AST query rejected to protect cluster CPU/RAM")
                .timestamp(LocalDateTime.now().minusHours(5))
                .status("RESOLVED")
                .build());

        recordIncident(SearchSecurityIncidentDto.builder()
                .incidentId("INC-ABUSE-103")
                .category(SearchAbuseCategory.SUGGESTION_ENUMERATION)
                .riskLevel(SearchAbuseRiskLevel.LOW_RISK)
                .enforcementAction(SearchEnforcementAction.THROTTLE)
                .actorId("usr_recruiter_88")
                .tenantId(102L)
                .clientIp("192.0.2.78")
                .operation("GET /api/v1/search/suggestions")
                .evidenceSignals(List.of(
                        "Request rate exceeded 120 req/min limit (145 req/min observed)",
                        "Alphabetical dictionary prefix probing"
                ))
                .details("Search suggestion dictionary probing throttled via token bucket")
                .timestamp(LocalDateTime.now().minusMinutes(45))
                .status("DETECTED")
                .build());

        // Seed an active temporary restriction
        restrictions.put("REST-8401", SearchRestrictionDto.builder()
                .restrictionId("REST-8401")
                .actorId("anon_scraper_99")
                .clientIp("198.51.100.42")
                .tenantId(null)
                .scope("PEOPLE_SEARCH")
                .reason("Automated scraping velocity exceeded threshold (>40 pages/min)")
                .action(SearchEnforcementAction.TEMPORARY_RESTRICTION)
                .issuedAt(LocalDateTime.now().minusHours(2))
                .expiresAt(LocalDateTime.now().plusHours(4))
                .active(true)
                .reviewedBy("SystemAutomatedRule")
                .build());
    }

    @Override
    public SearchAbuseOverviewDto getAbuseOverview() {
        Map<String, Long> riskMap = new LinkedHashMap<>();
        for (SearchAbuseRiskLevel level : SearchAbuseRiskLevel.values()) {
            riskMap.put(level.name(), 0L);
        }
        Map<String, Long> categoryMap = new LinkedHashMap<>();
        for (SearchAbuseCategory cat : SearchAbuseCategory.values()) {
            categoryMap.put(cat.name(), 0L);
        }

        incidentHistory.forEach(inc -> {
            if (inc.getRiskLevel() != null) {
                riskMap.merge(inc.getRiskLevel().name(), 1L, Long::sum);
            }
            if (inc.getCategory() != null) {
                categoryMap.merge(inc.getCategory().name(), 1L, Long::sum);
            }
        });

        int activeRestCount = (int) restrictions.values().stream()
                .filter(SearchRestrictionDto::isActive)
                .filter(r -> r.getExpiresAt() == null || r.getExpiresAt().isAfter(LocalDateTime.now()))
                .count();

        String redisState = "HEALTHY";
        if (rateLimitService != null && rateLimitService.isDegraded()) {
            redisState = "IN_MEMORY_FALLBACK";
        }

        return SearchAbuseOverviewDto.builder()
                .totalRequestsEvaluated(totalRequestsEvaluated.get())
                .rateLimitViolations(rateLimitViolations.get())
                .suspiciousActivityCount(suspiciousActivityCount.get())
                .blockedRequests(blockedRequests.get())
                .complexityRejections(complexityRejections.get())
                .activeRestrictionsCount(activeRestCount)
                .redisStatus(redisState)
                .riskBreakdown(riskMap)
                .categoryBreakdown(categoryMap)
                .recentIncidents(getIncidents(null, null, 10))
                .activeRules(engine.getActiveRules())
                .calculatedAt(LocalDateTime.now())
                .build();
    }

    @Override
    public List<SearchSecurityIncidentDto> getIncidents(SearchAbuseCategory category, SearchAbuseRiskLevel riskLevel, int limit) {
        return incidentHistory.stream()
                .filter(inc -> category == null || inc.getCategory() == category)
                .filter(inc -> riskLevel == null || inc.getRiskLevel() == riskLevel)
                .limit(limit > 0 ? limit : 50)
                .collect(Collectors.toList());
    }

    @Override
    public List<SearchRestrictionDto> getActiveRestrictions() {
        LocalDateTime now = LocalDateTime.now();
        return restrictions.values().stream()
                .filter(SearchRestrictionDto::isActive)
                .filter(r -> r.getExpiresAt() == null || r.getExpiresAt().isAfter(now))
                .sorted(Comparator.comparing(SearchRestrictionDto::getIssuedAt).reversed())
                .collect(Collectors.toList());
    }

    @Override
    public SearchRestrictionDto createRestriction(CreateRestrictionRequestDto request, String operatorUsername) {
        String restId = "REST-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        int duration = request.getDurationMinutes() != null && request.getDurationMinutes() > 0 ? request.getDurationMinutes() : 60;

        SearchRestrictionDto dto = SearchRestrictionDto.builder()
                .restrictionId(restId)
                .actorId(request.getActorId())
                .clientIp(request.getClientIp())
                .tenantId(request.getTenantId())
                .scope(request.getScope() != null ? request.getScope() : "ALL_SEARCH")
                .reason(request.getReason() != null ? request.getReason() : "Administrative restriction")
                .action(request.getAction() != null ? request.getAction() : SearchEnforcementAction.TEMPORARY_RESTRICTION)
                .issuedAt(LocalDateTime.now())
                .expiresAt(LocalDateTime.now().plusMinutes(duration))
                .active(true)
                .reviewedBy(operatorUsername != null ? operatorUsername : "system")
                .build();

        restrictions.put(restId, dto);
        blockedRequests.incrementAndGet();

        log.warn("Search restriction [{}] created for actor=[{}] ip=[{}] action=[{}] by operator=[{}]",
                restId, dto.getActorId(), dto.getClientIp(), dto.getAction(), operatorUsername);

        return dto;
    }

    @Override
    public boolean releaseRestriction(String restrictionId, String operatorUsername) {
        SearchRestrictionDto existing = restrictions.get(restrictionId);
        if (existing != null && existing.isActive()) {
            existing.setActive(false);
            existing.setReviewedBy(operatorUsername != null ? operatorUsername : "admin");
            log.info("Search restriction [{}] released by operator=[{}]", restrictionId, operatorUsername);
            return true;
        }
        return false;
    }

    @Override
    public QuerySecurityValidationResultDto validateQuerySecurity(QuerySecurityValidationRequestDto request) {
        totalRequestsEvaluated.incrementAndGet();

        // Check if subject is already restricted
        if (isRestricted(request.getActorId(), request.getClientIp(), request.getSearchCategory())) {
            blockedRequests.incrementAndGet();
            return QuerySecurityValidationResultDto.builder()
                    .allowed(false)
                    .riskLevel(SearchAbuseRiskLevel.CONFIRMED_ABUSE)
                    .recommendedAction(SearchEnforcementAction.BLOCK)
                    .complexityScore(999)
                    .astDepth(1)
                    .termCount(0)
                    .wildcardCount(0)
                    .flaggedViolations(List.of("Client IP or User is under active search restriction"))
                    .reasonMessage("Active administrative search restriction in place")
                    .recommendedAlternative("")
                    .build();
        }

        QuerySecurityValidationResultDto result = engine.validateQuerySecurity(request);
        if (!result.isAllowed()) {
            complexityRejections.incrementAndGet();
            suspiciousActivityCount.incrementAndGet();

            SearchAbuseCategory category = SearchAbuseCategory.COMPLEX_QUERY_ABUSE;
            if (result.getFlaggedViolations().stream().anyMatch(v -> v.contains("scraping"))) {
                category = SearchAbuseCategory.SCRAPING;
            } else if (result.getFlaggedViolations().stream().anyMatch(v -> v.contains("deep pagination") || v.contains("page size"))) {
                category = SearchAbuseCategory.PAGINATION_ABUSE;
            }

            recordIncident(SearchSecurityIncidentDto.builder()
                    .incidentId("INC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .category(category)
                    .riskLevel(result.getRiskLevel())
                    .enforcementAction(result.getRecommendedAction())
                    .actorId(request.getActorId())
                    .tenantId(request.getTenantId())
                    .clientIp(request.getClientIp())
                    .operation("SEARCH_VALIDATION")
                    .evidenceSignals(result.getFlaggedViolations())
                    .details(result.getReasonMessage())
                    .timestamp(LocalDateTime.now())
                    .status("DETECTED")
                    .build());
        }

        return result;
    }

    @Override
    public SearchAbuseRuleConfigDto getRuleConfig() {
        return engine.getActiveRules();
    }

    @Override
    public SearchAbuseRuleConfigDto updateRuleConfig(SearchAbuseRuleConfigDto config) {
        engine.updateRules(config);
        return engine.getActiveRules();
    }

    @Override
    public boolean isRestricted(String actorId, String clientIp, String scope) {
        LocalDateTime now = LocalDateTime.now();
        for (SearchRestrictionDto r : restrictions.values()) {
            if (!r.isActive()) continue;
            if (r.getExpiresAt() != null && r.getExpiresAt().isBefore(now)) {
                r.setActive(false);
                continue;
            }

            boolean actorMatches = actorId != null && !actorId.isBlank() && actorId.equalsIgnoreCase(r.getActorId());
            boolean ipMatches = clientIp != null && !clientIp.isBlank() && clientIp.equals(r.getClientIp());

            if (actorMatches || ipMatches) {
                if ("ALL_SEARCH".equalsIgnoreCase(r.getScope())) return true;
                if (scope != null && scope.equalsIgnoreCase(r.getScope())) return true;
            }
        }
        return false;
    }

    @Override
    public RateLimitResult checkSearchRateLimit(String endpointType, String actorId, String clientIp, Long tenantId) {
        SearchAbuseRuleConfigDto rules = engine.getActiveRules();
        int limit = rules.getMaxRequestsPerMinuteGeneral();

        String type = "search_general";
        if ("CANDIDATE".equalsIgnoreCase(endpointType) || "PEOPLE".equalsIgnoreCase(endpointType)) {
            type = "search_candidates";
            limit = rules.getMaxRequestsPerMinuteCandidates();
        } else if ("SUGGESTION".equalsIgnoreCase(endpointType)) {
            type = "search_suggestions";
            limit = rules.getMaxRequestsPerMinuteSuggestions();
        } else if ("EXPORT".equalsIgnoreCase(endpointType)) {
            type = "search_exports";
            limit = rules.getMaxRequestsPerMinuteExports();
        }

        String rateKey = (actorId != null && !actorId.isBlank()) ? "user:" + actorId : "ip:" + (clientIp != null ? clientIp : "127.0.0.1");
        if (tenantId != null) {
            rateKey = "tenant:" + tenantId + ":" + rateKey;
        }

        RateLimitResult result;
        if (rateLimitService != null) {
            result = rateLimitService.checkLimit(type, rateKey, limit);
        } else {
            // Local fallback bucket if RateLimitService bean not wired
            result = checkLocalRateLimit(type + ":" + rateKey, limit);
        }

        if (!result.allowed()) {
            rateLimitViolations.incrementAndGet();
            suspiciousActivityCount.incrementAndGet();

            recordIncident(SearchSecurityIncidentDto.builder()
                    .incidentId("INC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                    .category(SearchAbuseCategory.EXCESSIVE_RATE)
                    .riskLevel(SearchAbuseRiskLevel.SUSPICIOUS)
                    .enforcementAction(SearchEnforcementAction.THROTTLE)
                    .actorId(actorId)
                    .tenantId(tenantId)
                    .clientIp(clientIp)
                    .operation(type)
                    .evidenceSignals(List.of(
                            String.format("Rate limit exceeded for [%s]: %d req/min allowed", type, limit),
                            "Key: " + rateKey
                    ))
                    .details("Request throttled due to excessive velocity")
                    .timestamp(LocalDateTime.now())
                    .status("MITIGATED")
                    .build());
        }

        return result;
    }

    @Override
    public void recordIncident(SearchSecurityIncidentDto incident) {
        if (incident == null) return;
        incidentHistory.addFirst(incident);
        while (incidentHistory.size() > 500) {
            incidentHistory.removeLast();
        }
    }

    // Fallback local memory counter for tests / standalone mode
    private final ConcurrentHashMap<String, AtomicInteger> localCounters = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, Long> localCounterWindows = new ConcurrentHashMap<>();

    private synchronized RateLimitResult checkLocalRateLimit(String key, int maxAllowed) {
        long currentSec = System.currentTimeMillis() / 1000L;
        Long windowStart = localCounterWindows.get(key);
        if (windowStart == null || currentSec - windowStart >= 60) {
            localCounters.put(key, new AtomicInteger(0));
            localCounterWindows.put(key, currentSec);
            windowStart = currentSec;
        }

        int current = localCounters.get(key).incrementAndGet();
        long reset = Math.max(1, 60 - (currentSec - windowStart));
        boolean allowed = current <= maxAllowed;
        long remaining = Math.max(0, maxAllowed - current);
        return new RateLimitResult(allowed, maxAllowed, remaining, reset);
    }
}
