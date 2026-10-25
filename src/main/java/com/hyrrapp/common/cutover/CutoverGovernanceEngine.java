package com.hyrrapp.common.cutover;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * Evaluates production cutover readiness gates, ensures strict enforcement of
 * engineering safeguards (including PostgreSQL port 5432 restrictions), validates
 * data reconciliation checksums, and assesses monolith decommissioning readiness.
 */
public class CutoverGovernanceEngine {

    private static final Logger log = LoggerFactory.getLogger(CutoverGovernanceEngine.class);

    public record ReconciliationResult(
            String serviceName,
            boolean consistent,
            int totalKeysChecked,
            int matchingKeysCount,
            List<String> mismatchedKeyIdentifiers,
            String details
    ) {}

    public enum DecommissioningStatus {
        NOT_ASSESSED,
        IN_PROGRESS,
        READY_FOR_REVIEW,
        APPROVED,
        DECOMMISSIONED
    }

    public record DecommissioningAssessment(
            String legacyComponent,
            DecommissioningStatus status,
            List<String> blockingDependencies,
            boolean trafficFullyMigrated,
            boolean rollbackWindowExpired,
            String justification
    ) {}

    /**
     * Evaluates release gate prerequisites and assigns an evidence-based verdict.
     * Crucial rule: An automated agent CANNOT grant itself GO status without explicit human approval.
     */
    public CutoverGateVerdict evaluateGate(ServiceCutoverAssessment assessment) {
        Objects.requireNonNull(assessment, "assessment must not be null");

        // Safeguard Rule: Check PostgreSQL port 5432 prohibition
        if ("5432".equals(assessment.getDatabaseTargetPort())) {
            assessment.setGateVerdict(CutoverGateVerdict.BLOCKED);
            assessment.setVerdictJustification("BLOCKED: Phase 6 Safeguard violation - targets prohibited PostgreSQL port 5432.");
            return CutoverGateVerdict.BLOCKED;
        }

        List<String> failureReasons = new ArrayList<>();

        if (!assessment.isIndependentBuildVerified()) {
            failureReasons.add("Independent service build is not verified");
        }
        if (!assessment.isIndependentStartupVerified()) {
            failureReasons.add("Independent service startup is not verified");
        }
        if (!assessment.isRuntimeConfigurationValid()) {
            failureReasons.add("Runtime configuration isolation is invalid or unverified");
        }
        if (!assessment.isSecurityParityVerified()) {
            failureReasons.add("Security parity / role authorization is not verified");
        }
        if (!assessment.isTenantIsolationVerified()) {
            failureReasons.add("Tenant isolation parity is unverified");
        }
        if (!assessment.isApiCompatibilityVerified()) {
            failureReasons.add("API contract compatibility is not verified");
        }
        if (!assessment.isServiceOwnedDataVerified()) {
            failureReasons.add("Service-owned data boundaries unresolved (shared database tables/schema with monolith)");
        }
        if (!assessment.isDatabaseMigrationSafe()) {
            failureReasons.add("Database migration safety or expand-contract validation is missing");
        }
        if (!assessment.isRollbackPlanTested()) {
            failureReasons.add("Rollback procedures are not safely tested or unverified");
        }
        if (!assessment.isPerformanceAccepted()) {
            failureReasons.add("Performance benchmarks do not satisfy SLA acceptance criteria");
        }
        if (!assessment.isObservabilityConfigured()) {
            failureReasons.add("Distributed observability / alerting is not configured");
        }
        if (!assessment.isDisasterRecoveryVerified()) {
            failureReasons.add("Disaster recovery / backup restore prerequisites are unverified");
        }

        // Check if any registered mandatory prerequisite failed
        for (CutoverPrerequisite prereq : assessment.getPrerequisites()) {
            if (prereq.mandatory() && !prereq.satisfied()) {
                failureReasons.add("Mandatory prerequisite failed: " + prereq.name() + " (" + prereq.evidenceOrReason() + ")");
            }
        }

        if (!failureReasons.isEmpty()) {
            assessment.setGateVerdict(CutoverGateVerdict.NO_GO);
            assessment.setVerdictJustification("NO-GO: Unresolved mandatory requirements: " + String.join("; ", failureReasons));
            return CutoverGateVerdict.NO_GO;
        }

        // Mandatory Safeguard Rule 5 & 14: Automated agent cannot self-approve production cutover
        if (!assessment.isHumanCutoverApproved()) {
            assessment.setGateVerdict(CutoverGateVerdict.NO_GO);
            assessment.setVerdictJustification("NO-GO: Technical prerequisites met, but required human release owner cutover approval is NOT recorded.");
            return CutoverGateVerdict.NO_GO;
        }

        assessment.setGateVerdict(CutoverGateVerdict.GO);
        assessment.setVerdictJustification("GO: All mandatory prerequisites verified and human release authorization confirmed.");
        return CutoverGateVerdict.GO;
    }

    /**
     * Mandatory PostgreSQL Port 5432 Safety Assertion.
     * Prevents any tool or script from executing against the forbidden port.
     */
    public void assertPostgresSafety(String targetUrlOrPort) {
        if (targetUrlOrPort == null) {
            return;
        }
        if (targetUrlOrPort.contains(":5432") || targetUrlOrPort.trim().equals("5432")) {
            throw new SecurityException("Phase 6 Mandatory Violation: Prohibited connection to PostgreSQL port 5432 detected: " + targetUrlOrPort);
        }
    }

    /**
     * Compares source (monolith) and target (service) checksums to guarantee data consistency
     * without exposing sensitive PII.
     */
    public ReconciliationResult verifyDataReconciliation(
            String serviceName,
            Map<String, String> sourceChecksums,
            Map<String, String> targetChecksums
    ) {
        Objects.requireNonNull(serviceName, "serviceName must not be null");
        Objects.requireNonNull(sourceChecksums, "sourceChecksums must not be null");
        Objects.requireNonNull(targetChecksums, "targetChecksums must not be null");

        List<String> mismatches = new ArrayList<>();
        int matches = 0;

        for (Map.Entry<String, String> entry : sourceChecksums.entrySet()) {
            String id = entry.getKey();
            String sourceHash = entry.getValue();
            String targetHash = targetChecksums.get(id);

            if (targetHash == null || !targetHash.equals(sourceHash)) {
                mismatches.add(id);
            } else {
                matches++;
            }
        }

        // Also check if target has extra keys not present in source
        for (String targetKey : targetChecksums.keySet()) {
            if (!sourceChecksums.containsKey(targetKey)) {
                mismatches.add(targetKey + " (orphan in target)");
            }
        }

        boolean consistent = mismatches.isEmpty();
        String details = consistent
                ? String.format("All %d records verified identical between source and target.", matches)
                : String.format("Found %d discrepancies across %d total evaluated records.", mismatches.size(), sourceChecksums.size());

        return new ReconciliationResult(serviceName, consistent, sourceChecksums.size(), matches, mismatches, details);
    }

    /**
     * Assesses whether a legacy monolith component is eligible for decommissioning review
     * per Phase 15 guidelines.
     */
    public DecommissioningAssessment evaluateDecommissioningReadiness(
            String legacyComponent,
            List<String> remainingDependencies,
            boolean trafficFullyMigrated,
            boolean rollbackWindowExpired,
            boolean humanDecommissioningApproved
    ) {
        List<String> blockers = new ArrayList<>();

        if (remainingDependencies != null && !remainingDependencies.isEmpty()) {
            blockers.addAll(remainingDependencies);
        }
        if (!trafficFullyMigrated) {
            blockers.add("Traffic is not 100% migrated to target service");
        }
        if (!rollbackWindowExpired) {
            blockers.add("Post-cutover observation & rollback window has not expired");
        }

        if (!blockers.isEmpty()) {
            return new DecommissioningAssessment(
                    legacyComponent,
                    DecommissioningStatus.IN_PROGRESS,
                    blockers,
                    trafficFullyMigrated,
                    rollbackWindowExpired,
                    "Decommissioning blocked by active dependencies or ongoing observation window."
            );
        }

        if (!humanDecommissioningApproved) {
            return new DecommissioningAssessment(
                    legacyComponent,
                    DecommissioningStatus.READY_FOR_REVIEW,
                    Collections.emptyList(),
                    trafficFullyMigrated,
                    rollbackWindowExpired,
                    "Technical decommissioning criteria satisfied; awaiting explicit human decommissioning approval."
            );
        }

        return new DecommissioningAssessment(
                legacyComponent,
                DecommissioningStatus.APPROVED,
                Collections.emptyList(),
                trafficFullyMigrated,
                rollbackWindowExpired,
                "Decommissioning approved by human release authority."
        );
    }
}
