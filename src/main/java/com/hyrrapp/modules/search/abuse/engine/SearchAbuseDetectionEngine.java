package com.hyrrapp.modules.search.abuse.engine;

import com.hyrrapp.modules.search.abuse.dto.SearchAbuseDtos.*;
import lombok.Getter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

/**
 * Deterministic, multi-signal abuse detection and query complexity evaluation engine for HUSP Module 84.
 */
@Slf4j
@Component
public class SearchAbuseDetectionEngine {

    @Getter
    private volatile SearchAbuseRuleConfigDto activeRules;

    // In-memory sliding tracker for client pagination velocities and enumeration detection
    private final ConcurrentHashMap<String, ClientAccessTracker> clientTrackers = new ConcurrentHashMap<>();

    public SearchAbuseDetectionEngine() {
        this.activeRules = SearchAbuseRuleConfigDto.builder()
                .maxRequestsPerMinuteGeneral(180)
                .maxRequestsPerMinuteCandidates(60)
                .maxRequestsPerMinuteSuggestions(120)
                .maxRequestsPerMinuteExports(10)
                .maxAstDepth(6)
                .maxTermsLimit(30)
                .maxWildcardsLimit(5)
                .maxPageSizeLimit(100)
                .maxPaginationWindow(10_000)
                .scrapingVelocityThreshold(20)
                .failSafeActive(true)
                .build();
    }

    public void updateRules(SearchAbuseRuleConfigDto newRules) {
        if (newRules != null) {
            this.activeRules = newRules;
            log.info("Search abuse detection rules updated: maxDepth={}, maxTerms={}, maxWildcards={}, maxPageSize={}",
                    newRules.getMaxAstDepth(), newRules.getMaxTermsLimit(), newRules.getMaxWildcardsLimit(), newRules.getMaxPageSizeLimit());
        }
    }

    /**
     * Evaluates query syntax, depth, wildcards, and disjunctions for computational complexity abuse.
     */
    public QuerySecurityValidationResultDto validateQuerySecurity(QuerySecurityValidationRequestDto request) {
        String q = request.getQuery() != null ? request.getQuery().trim() : "";
        List<String> violations = new ArrayList<>();

        int termCount = 0;
        int maxDepth = 1;
        int wildcardCount = 0;
        int disjunctionCount = 0;

        if (!q.isEmpty()) {
            String[] tokens = q.split("\\s+");
            termCount = tokens.length;

            int depth = 1;
            for (char c : q.toCharArray()) {
                if (c == '(' || c == '[' || c == '{') {
                    depth++;
                    if (depth > maxDepth) maxDepth = depth;
                } else if (c == ')' || c == ']' || c == '}') {
                    depth = Math.max(1, depth - 1);
                }
            }

            for (char c : q.toCharArray()) {
                if (c == '*' || c == '%' || c == '?') {
                    wildcardCount++;
                }
            }

            for (String token : tokens) {
                if (token.equalsIgnoreCase("OR") || token.equals("||")) {
                    disjunctionCount++;
                }
            }
        }

        // Evaluate complexity score
        int complexityScore = termCount + (maxDepth * 5) + (wildcardCount * 10) + (disjunctionCount * 3);

        if (maxDepth > activeRules.getMaxAstDepth()) {
            violations.add(String.format("Boolean nesting depth [%d] exceeds safe ceiling [%d]", maxDepth, activeRules.getMaxAstDepth()));
        }
        if (termCount > activeRules.getMaxTermsLimit()) {
            violations.add(String.format("Term count [%d] exceeds complexity threshold [%d]", termCount, activeRules.getMaxTermsLimit()));
        }
        if (wildcardCount > activeRules.getMaxWildcardsLimit()) {
            violations.add(String.format("Wildcard count [%d] exceeds safe threshold [%d]", wildcardCount, activeRules.getMaxWildcardsLimit()));
        }

        // Validate pagination
        Integer pageSize = request.getPageSize() != null ? request.getPageSize() : 20;
        Integer pageNumber = request.getPageNumber() != null ? request.getPageNumber() : 0;

        if (pageSize > activeRules.getMaxPageSizeLimit()) {
            violations.add(String.format("Requested page size [%d] exceeds limit [%d]", pageSize, activeRules.getMaxPageSizeLimit()));
        }
        long windowOffset = (long) pageNumber * pageSize;
        if (windowOffset > activeRules.getMaxPaginationWindow()) {
            violations.add(String.format("Result window offset [%d] exceeds maximum deep pagination ceiling [%d]", windowOffset, activeRules.getMaxPaginationWindow()));
        }

        // Check rapid scraping velocity
        String clientKey = resolveClientKey(request.getClientIp(), request.getActorId());
        ClientAccessTracker tracker = clientTrackers.computeIfAbsent(clientKey, k -> new ClientAccessTracker());
        boolean scrapingDetected = tracker.recordAndCheckScraping(pageNumber, activeRules.getScrapingVelocityThreshold());
        if (scrapingDetected) {
            violations.add("Rapid sequential pagination pattern detected indicating automated scraping");
        }

        // Determine risk level & action
        SearchAbuseRiskLevel riskLevel;
        SearchEnforcementAction action;
        boolean allowed;

        if (violations.isEmpty()) {
            riskLevel = SearchAbuseRiskLevel.NORMAL;
            action = SearchEnforcementAction.ALLOW;
            allowed = true;
        } else if (violations.size() == 1 && !scrapingDetected && windowOffset <= activeRules.getMaxPaginationWindow()) {
            riskLevel = SearchAbuseRiskLevel.LOW_RISK;
            action = SearchEnforcementAction.THROTTLE;
            allowed = false;
        } else if (scrapingDetected || windowOffset > activeRules.getMaxPaginationWindow()) {
            riskLevel = SearchAbuseRiskLevel.HIGH_RISK;
            action = SearchEnforcementAction.TEMPORARY_RESTRICTION;
            allowed = false;
        } else {
            riskLevel = SearchAbuseRiskLevel.SUSPICIOUS;
            action = SearchEnforcementAction.THROTTLE;
            allowed = false;
        }

        String reason = violations.isEmpty() ? "Query adheres to search security parameters" : String.join("; ", violations);
        String recommendation = buildRecommendation(q, maxDepth, termCount, wildcardCount);

        return QuerySecurityValidationResultDto.builder()
                .allowed(allowed)
                .riskLevel(riskLevel)
                .recommendedAction(action)
                .complexityScore(complexityScore)
                .astDepth(maxDepth)
                .termCount(termCount)
                .wildcardCount(wildcardCount)
                .flaggedViolations(violations)
                .reasonMessage(reason)
                .recommendedAlternative(recommendation)
                .build();
    }

    private String buildRecommendation(String q, int depth, int terms, int wildcards) {
        if (q.isEmpty()) return "";
        String rec = q;
        if (wildcards > activeRules.getMaxWildcardsLimit()) {
            rec = rec.replace("*", "").replace("%", "").replace("?", "");
        }
        if (terms > activeRules.getMaxTermsLimit()) {
            String[] tokens = rec.split("\\s+");
            rec = Arrays.stream(tokens).limit(activeRules.getMaxTermsLimit()).collect(Collectors.joining(" "));
        }
        return rec;
    }

    private String resolveClientKey(String ip, String actorId) {
        if (actorId != null && !actorId.isBlank() && !"anonymous".equalsIgnoreCase(actorId)) {
            return "user:" + actorId;
        }
        return "ip:" + (ip != null ? ip : "127.0.0.1");
    }

    static class ClientAccessTracker {
        private final AtomicInteger sequentialPageCount = new AtomicInteger(0);
        private volatile int lastPage = -1;
        private volatile long lastAccessEpochSec = Instant.now().getEpochSecond();

        synchronized boolean recordAndCheckScraping(int currentPage, int velocityThreshold) {
            long nowSec = Instant.now().getEpochSecond();
            if (nowSec - lastAccessEpochSec > 30) {
                // Reset window every 30 seconds
                sequentialPageCount.set(0);
            }
            lastAccessEpochSec = nowSec;

            if (currentPage == lastPage + 1) {
                int count = sequentialPageCount.incrementAndGet();
                lastPage = currentPage;
                return count >= velocityThreshold;
            } else {
                lastPage = currentPage;
                sequentialPageCount.set(1);
                return false;
            }
        }
    }
}

