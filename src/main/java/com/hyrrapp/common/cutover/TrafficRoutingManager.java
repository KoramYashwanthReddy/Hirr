package com.hyrrapp.common.cutover;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Coordinates safe, gradual traffic shifting (Canary / Strangler Fig) between
 * the legacy modular monolith and new candidate microservices.
 * Supports deterministic tenant hashing, emergency 100% rollback to monolith,
 * and immutable audit logging.
 */
public class TrafficRoutingManager {

    private static final Logger log = LoggerFactory.getLogger(TrafficRoutingManager.class);

    public enum RouteDestination {
        MONOLITH,
        CANARY_SERVICE
    }

    public record RoutingAuditEntry(
            String serviceName,
            int previousPercentage,
            int newPercentage,
            String operator,
            String reason,
            Instant timestamp
    ) {}

    private final Map<String, Integer> serviceTrafficPercentage = new ConcurrentHashMap<>();
    private final List<RoutingAuditEntry> auditLog = new CopyOnWriteArrayList<>();

    public TrafficRoutingManager() {
    }

    /**
     * Retrieves the current canary percentage allocated to the given service (0 - 100).
     */
    public int getCanaryPercentage(String serviceName) {
        return serviceTrafficPercentage.getOrDefault(serviceName, 0);
    }

    /**
     * Resolves which destination handles a given request based on tenant/entity key.
     * Uses deterministic hashing to ensure sticky routing per tenant/user.
     */
    public RouteDestination resolveDestination(String serviceName, String routingKey) {
        int percentage = getCanaryPercentage(serviceName);
        if (percentage <= 0) {
            return RouteDestination.MONOLITH;
        }
        if (percentage >= 100) {
            return RouteDestination.CANARY_SERVICE;
        }

        if (routingKey == null || routingKey.isBlank()) {
            // Default to monolith when deterministic key is missing for safety
            return RouteDestination.MONOLITH;
        }

        // Deterministic hash bucket [0, 99]
        int hash = Math.abs(routingKey.hashCode()) % 100;
        return (hash < percentage) ? RouteDestination.CANARY_SERVICE : RouteDestination.MONOLITH;
    }

    /**
     * Adjusts the canary routing percentage with strict release gate validation.
     *
     * @param assessment Candidate service evaluation record
     * @param targetPercentage New percentage (0 to 100)
     * @param operator Human operator or authorized automation ID
     * @param reason Documented rationale for traffic shift
     */
    public synchronized void adjustTraffic(
            ServiceCutoverAssessment assessment,
            int targetPercentage,
            String operator,
            String reason
    ) {
        Objects.requireNonNull(assessment, "assessment must not be null");
        Objects.requireNonNull(operator, "operator must not be null");
        Objects.requireNonNull(reason, "reason must not be null");

        if (targetPercentage < 0 || targetPercentage > 100) {
            throw new IllegalArgumentException("Traffic percentage must be between 0 and 100, got: " + targetPercentage);
        }

        String serviceName = assessment.getServiceName();

        // Safety Gate: If shifting traffic above 0%, service must have GO or CONDITIONAL_GO verdict
        if (targetPercentage > 0) {
            if (assessment.getGateVerdict() != CutoverGateVerdict.GO &&
                assessment.getGateVerdict() != CutoverGateVerdict.CONDITIONAL_GO) {
                throw new IllegalStateException(String.format(
                        "Cannot route traffic to '%s': Release gate verdict is '%s' (%s). Traffic increase blocked.",
                        serviceName, assessment.getGateVerdict(), assessment.getVerdictJustification()));
            }

            if (!assessment.isHumanCutoverApproved()) {
                throw new IllegalStateException(String.format(
                        "Cannot route traffic to '%s': Human release cutover authorization is missing.",
                        serviceName));
            }

            // Port 5432 safety check
            if ("5432".equals(assessment.getDatabaseTargetPort())) {
                throw new SecurityException("Violation of Phase 6 Mandatory Safeguard: Service targets forbidden PostgreSQL port 5432.");
            }
        }

        int previous = getCanaryPercentage(serviceName);
        serviceTrafficPercentage.put(serviceName, targetPercentage);

        RoutingAuditEntry entry = new RoutingAuditEntry(serviceName, previous, targetPercentage, operator, reason, Instant.now());
        auditLog.add(entry);

        log.info("Traffic shifted for '{}': {}% -> {}% by {} (Reason: {})",
                serviceName, previous, targetPercentage, operator, reason);
    }

    /**
     * Emergency Abort / Route-Back: Instantly forces traffic back to 100% MONOLITH (0% canary).
     */
    public synchronized void emergencyRollbackToMonolith(String serviceName, String operator, String failureReason) {
        int previous = getCanaryPercentage(serviceName);
        serviceTrafficPercentage.put(serviceName, 0);

        RoutingAuditEntry entry = new RoutingAuditEntry(
                serviceName,
                previous,
                0,
                operator,
                "EMERGENCY ROLLBACK: " + failureReason,
                Instant.now()
        );
        auditLog.add(entry);

        log.warn("EMERGENCY ROUTING ROLLBACK executed for '{}': Traffic shifted from {}% to 0% (Monolith 100%). Reason: {}",
                serviceName, previous, failureReason);
    }

    /**
     * Returns an unmodifiable view of all recorded routing transitions.
     */
    public List<RoutingAuditEntry> getAuditTrail() {
        return Collections.unmodifiableList(auditLog);
    }
}
