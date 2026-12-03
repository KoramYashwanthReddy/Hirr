package com.hyrrapp.common.communication;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.util.AntPathMatcher;
import org.springframework.util.StringUtils;

import java.util.*;

/**
 * Enterprise caller-to-receiver service authorization evaluator (Module 11 / AC-07).
 *
 * <p>Enforces the principle of least privilege across internal service-to-service communication paths.
 * Even after a caller proves its workload identity cryptographically (via HMAC or mTLS),
 * it is restricted only to approved endpoints and operations explicitly permitted by the authorization matrix.</p>
 */
@Slf4j
@Component
public class InternalServiceAuthorizer {

    private final AntPathMatcher pathMatcher = new AntPathMatcher();
    private final Map<String, List<AuthorizationRule>> serviceRules = new HashMap<>();

    public record AuthorizationRule(String receiverService, String method, String pathPattern, String description) {}

    public InternalServiceAuthorizer() {
        initDefaultMatrix();
    }

    private void initDefaultMatrix() {
        // 1. Gateway permissions: permitted to invoke all downstream routed internal interfaces
        allow("hirrapp-gateway", "*", "/internal/**", "Gateway internal route routing");
        allow("hyrrapp-gateway", "*", "/internal/**", "Gateway internal route routing");

        // 2. Monolith permissions: permitted to query billing entitlements and dispatch notifications
        allow("hirrapp-monolith", "GET", "/internal/billing/entitlements/**", "Query tenant subscription entitlements");
        allow("hirrapp-monolith", "POST", "/internal/notifications/dispatch", "Dispatch transactional notifications");
        allow("hirrapp-monolith", "POST", "/internal/notifications/webhook", "Dispatch outbound webhooks");
        allow("hirrapp-core", "GET", "/internal/billing/entitlements/**", "Query tenant subscription entitlements");
        allow("hirrapp-core", "POST", "/internal/notifications/dispatch", "Dispatch transactional notifications");
        allow("hyrrapp-core", "POST", "/internal/notifications/dispatch", "Dispatch transactional notifications");

        // 3. Billing Service permissions: permitted to dispatch billing-related notifications & webhooks
        allow("hyrrapp-billing-service", "POST", "/internal/notifications/dispatch", "Dispatch invoice & payment receipts");
        allow("hyrrapp-billing-service", "POST", "/internal/notifications/webhook", "Dispatch payment lifecycle webhooks");
        allow("hyrrapp-billing-service", "POST", "/internal/v1/iam/enforcement/evaluate", "Remote canonical authorization evaluation");
        allow("hyrrapp-billing-service", "GET", "/internal/v1/iam/enforcement/snapshots/active", "Retrieve verified policy snapshot");
        allow("hyrrapp-billing-service", "POST", "/internal/v1/iam/enforcement/consumers/acknowledge", "Acknowledge policy release");
        allow("hyrrapp-notification-service", "GET", "/internal/v1/iam/enforcement/snapshots/active", "Retrieve verified policy snapshot");
        allow("hyrrapp-notification-service", "POST", "/internal/v1/iam/enforcement/consumers/acknowledge", "Acknowledge policy release");
        allow("hirrapp-monolith", "POST", "/internal/v1/iam/enforcement/**", "Monolith internal enforcement coordination");
        allow("hyrrapp-core", "POST", "/internal/v1/iam/enforcement/**", "Core internal enforcement coordination");
        allow("hirrapp-billing", "POST", "/internal/notifications/dispatch", "Dispatch invoice & payment receipts");

        // 4. Background Workers & Jobs: permitted to trigger batch jobs and status evaluations
        allow("hirrapp-worker", "POST", "/internal/**", "Worker batch processing");
        allow("hyrrapp-worker", "POST", "/internal/**", "Worker batch processing");
        allow("hirrapp-jobs", "GET", "/internal/billing/entitlements/**", "Job posting entitlement checks");
        allow("hyrrapp-jobs", "GET", "/internal/billing/entitlements/**", "Job posting entitlement checks");
        allow("hyrrapp-jobs", "POST", "/internal/jobs/sync", "Trigger authorized job synchronization");

        // 5. Interview Service permissions
        allow("hirrapp-interview", "POST", "/internal/notifications/**", "Interview notification & webhook dispatch");
        allow("hyrrapp-interview", "POST", "/internal/notifications/**", "Interview notification & webhook dispatch");

        // 6. Calendar & Recruitment Worker permissions
        allow("calendar-sync-service", "*", "/internal/**", "Calendar sync service internal integration");
        allow("calendar-service", "*", "/internal/**", "Calendar service internal integration");
        allow("recruitment-worker", "*", "/internal/**", "Recruitment worker internal integration");
    }

    public synchronized void allow(String callerService, String method, String pathPattern, String description) {
        String key = normalize(callerService);
        serviceRules.computeIfAbsent(key, k -> new ArrayList<>())
                .add(new AuthorizationRule("*", method.toUpperCase(), pathPattern, description));
    }

    public synchronized void allow(String callerService, String receiverService, String method, String pathPattern, String description) {
        String key = normalize(callerService);
        serviceRules.computeIfAbsent(key, k -> new ArrayList<>())
                .add(new AuthorizationRule(normalize(receiverService), method.toUpperCase(), pathPattern, description));
    }

    /**
     * Evaluates whether an authenticated caller service is authorized to execute the given operation.
     *
     * @param callerService   authenticated caller workload identifier
     * @param receiverService target receiving service
     * @param method          HTTP method (e.g. GET, POST)
     * @param path            target URI path
     * @return true if an explicit authorization rule allows the invocation, false otherwise
     */
    public boolean isAuthorized(String callerService, String receiverService, String method, String path) {
        if (!StringUtils.hasText(callerService) || !StringUtils.hasText(path)) {
            return false;
        }

        String callerKey = normalize(callerService);
        List<AuthorizationRule> rules = serviceRules.get(callerKey);
        if (rules == null || rules.isEmpty()) {
            log.warn("Access DENIED: No authorization rules defined for internal caller '{}'", callerService);
            return false;
        }

        String normalizedMethod = method != null ? method.trim().toUpperCase() : "GET";
        String normalizedReceiver = normalize(receiverService);

        for (AuthorizationRule rule : rules) {
            boolean receiverMatch = "*".equals(rule.receiverService()) || rule.receiverService().equalsIgnoreCase(normalizedReceiver);
            boolean methodMatch = "*".equals(rule.method()) || rule.method().equalsIgnoreCase(normalizedMethod);
            boolean pathMatch = pathMatcher.match(rule.pathPattern(), path);

            if (receiverMatch && methodMatch && pathMatch) {
                return true;
            }
        }

        log.warn("Access DENIED: Caller '{}' not authorized for {} {} on receiver '{}'",
                callerService, method, path, receiverService);
        return false;
    }

    private String normalize(String serviceName) {
        return serviceName != null ? serviceName.trim().toLowerCase() : "";
    }
}

