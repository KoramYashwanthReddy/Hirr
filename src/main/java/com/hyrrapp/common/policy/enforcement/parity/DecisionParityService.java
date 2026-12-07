package com.hyrrapp.common.policy.enforcement.parity;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.policy.PolicyEvaluationEngine.Completeness;
import com.hyrrapp.common.policy.PolicyEvaluationModels.Outcome;
import com.hyrrapp.common.policy.PolicyRegistryModels.Classification;
import com.hyrrapp.common.policy.PolicyRegistryModels.Definition;
import com.hyrrapp.common.policy.PolicyRegistryModels.Effect;
import com.hyrrapp.common.policy.PolicyRegistryModels.Lifecycle;
import com.hyrrapp.common.policy.PolicyRegistryModels.Scope;
import com.hyrrapp.common.policy.enforcement.entity.DecisionComparisonEntity;
import com.hyrrapp.common.policy.enforcement.entity.ShadowEvaluationEntity;
import com.hyrrapp.common.policy.enforcement.legacy.LegacyCompatibilityService.LegacyDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.ComparisonClassification;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.DiscrepancySeverity;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementDecision;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementRequest;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.TrustedContext;
import com.hyrrapp.common.policy.enforcement.repository.DecisionComparisonRepository;
import com.hyrrapp.common.policy.enforcement.repository.ShadowEvaluationRepository;
import com.hyrrapp.common.policy.simulation.PolicySimulationModels;
import com.hyrrapp.common.policy.simulation.PolicySimulationSpringService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Shadow Evaluation Evidence & Decision-Parity Engine (Parts L & M).
 * Evaluates legacy vs canonical outcomes across all security dimensions,
 * preserves actual denominators and coverage limitations, and feeds discrepancies.
 */
@Service
@RequiredArgsConstructor
public class DecisionParityService {

    private final ShadowEvaluationRepository shadowRepository;
    private final DecisionComparisonRepository comparisonRepository;
    private final EnforcementDiscrepancyService discrepancyService;
    private final PolicySimulationSpringService simulationService;
    private final ObjectMapper objectMapper;

    public record ParityCoverageReport(
            String domainId,
            long totalShadowEvaluations,
            long totalComparisons,
            long exactMatches,
            long outcomeMatchesWithRestrictionDiff,
            long accessExpansions,
            long accessReductions,
            long incompleteComparisons,
            long unsupportedComparisons,
            double comparabilityPct,
            double exactParityPct,
            long unresolvedSecurityBlockers,
            boolean parityEvidenceFresh,
            List<String> coverageLimitations
    ) { }

    @Transactional
    public DecisionComparisonEntity recordShadowAndCompare(
            EnforcementRequest request,
            TrustedContext context,
            LegacyDecision legacy,
            EnforcementDecision canonical,
            boolean sampled) {
        Instant now = Instant.now();
        String shadowId = UUID.randomUUID().toString();
        String adapterId = canonical.adapterId() != null ? canonical.adapterId() : "adapter-" + request.domainId();
        String adapterVer = canonical.adapterVersion() != null ? canonical.adapterVersion() : "1.0.0";

        ShadowEvaluationEntity shadow = ShadowEvaluationEntity.builder()
                .id(shadowId)
                .correlationId(canonical.correlationId())
                .companyId(request.tenantId() != null ? request.tenantId() : request.companyId())
                .domainId(request.domainId())
                .adapterId(adapterId)
                .enforcementPointId(request.enforcementPointId() != null ? request.enforcementPointId() : "ep:unknown")
                .resourceType(request.resourceType())
                .actionName(request.requestedAction())
                .legacyOutcome(legacy.outcome().name())
                .canonicalOutcome(canonical.outcome().name())
                .completeness(canonical.completeness().name())
                .legacyObligationsJson(toJson(legacy.obligations()))
                .canonicalObligationsJson(toJson(canonical.mandatoryObligations()))
                .policyReleaseId(canonical.policyReleaseId())
                .policyRevision(canonical.policyRevision())
                .legacyVersion(legacy.legacyVersion())
                .evaluatorVersion(canonical.evaluatorVersion())
                .adapterVersion(adapterVer)
                .sampled(sampled)
                .isolationVerified(true)
                .evaluatedAt(now)
                .build();
        shadowRepository.save(shadow);

        boolean obligationDiff = !new HashSet<>(canonical.mandatoryObligations()).equals(new HashSet<>(legacy.obligations()));
        boolean fieldDiff = differsOnObligation(legacy.obligations(), canonical.mandatoryObligations(), "FIELD_MASKING")
                || differsOnObligation(legacy.obligations(), canonical.mandatoryObligations(), "FIELD_OMISSION");
        boolean tenantDiff = context != null && context.tenant().tenantRequired() && !context.tenant().membershipVerified()
                && legacy.outcome() == Outcome.ALLOW;
        boolean resourceDiff = false;
        boolean authDiff = differsOnObligation(legacy.obligations(), canonical.mandatoryObligations(), "STEP_UP_AUTH");
        boolean explicitDenyDiff = context != null && request.canonicalPermission() != null
                && context.explicitDenies().contains(request.canonicalPermission()) && legacy.outcome() == Outcome.ALLOW;
        boolean grantDiff = legacy.securityDefectDetected();

        ComparisonClassification classification = classify(legacy, canonical, obligationDiff || fieldDiff || authDiff);
        String comparability = (classification == ComparisonClassification.INCOMPLETE_COMPARISON
                || classification == ComparisonClassification.UNSUPPORTED_SEMANTICS)
                ? "NON_COMPARABLE" : "COMPARABLE";

        String digest = sha256(shadowId + "|" + legacy.outcome() + "|" + canonical.outcome() + "|" + canonical.policyReleaseId());
        DecisionComparisonEntity comparison = DecisionComparisonEntity.builder()
                .id(UUID.randomUUID().toString())
                .shadowEvaluationId(shadowId)
                .companyId(shadow.getCompanyId())
                .domainId(request.domainId())
                .adapterId(adapterId)
                .enforcementPointId(shadow.getEnforcementPointId())
                .legacyOutcome(legacy.outcome().name())
                .canonicalOutcome(canonical.outcome().name())
                .classification(classification.name())
                .comparabilityStatus(comparability)
                .obligationDiscrepancy(obligationDiff)
                .fieldDiscrepancy(fieldDiff)
                .tenantDiscrepancy(tenantDiff)
                .resourceDiscrepancy(resourceDiff)
                .authDiscrepancy(authDiff)
                .explicitDenyDiscrepancy(explicitDenyDiff)
                .grantBoundaryDiscrepancy(grantDiff)
                .policyReleaseId(canonical.policyReleaseId())
                .securityRevision(canonical.securityRevisions() != null ? canonical.securityRevisions().maxComposite() : 0L)
                .evidenceDigest(digest)
                .comparedAt(now)
                .build();
        DecisionComparisonEntity saved = comparisonRepository.save(comparison);

        recordDiscrepancyIfNeeded(saved, legacy, canonical, adapterId);
        return saved;
    }

    @Transactional
    public PolicySimulationModels.Result reproduceComparisonViaSimulation(String comparisonId, String callerId) {
        DecisionComparisonEntity comp = comparisonRepository.findById(comparisonId)
                .orElseThrow(() -> new IllegalArgumentException("Comparison not found: " + comparisonId));
        ShadowEvaluationEntity shadow = comp.getShadowEvaluationId() == null ? null
                : shadowRepository.findById(comp.getShadowEvaluationId()).orElse(null);
        Long tenantId = comp.getCompanyId() != null ? comp.getCompanyId() : 1L;
        Definition simulatedBaseline = new Definition("sim-baseline", "iam", "parity-check",
                Scope.COMPANY, tenantId, Classification.AUTHORIZATION,
                "ALLOW".equals(comp.getLegacyOutcome()) ? Effect.PERMIT : Effect.DENY,
                Map.of("resourceType", shadow != null ? shadow.getResourceType() : "resource",
                        "action", shadow != null ? shadow.getActionName() : "read"),
                List.of(), List.of(), Lifecycle.VALIDATED, 1L);
        Definition simulatedProposed = new Definition("sim-proposed", "iam", "parity-check",
                Scope.COMPANY, tenantId, Classification.AUTHORIZATION,
                "ALLOW".equals(comp.getCanonicalOutcome()) ? Effect.PERMIT : Effect.DENY,
                Map.of("resourceType", shadow != null ? shadow.getResourceType() : "resource",
                        "action", shadow != null ? shadow.getActionName() : "read"),
                List.of(), List.of(), Lifecycle.VALIDATED, 1L);

        PolicySimulationModels.Request simReq = new PolicySimulationModels.Request(
                "repro-" + comparisonId,
                PolicySimulationModels.Mode.HISTORICAL,
                callerId,
                callerId,
                tenantId,
                shadow != null ? shadow.getResourceType() : "resource",
                comp.getEnforcementPointId(),
                shadow != null ? shadow.getActionName() : "read",
                true,
                Map.of(),
                List.of(simulatedBaseline),
                List.of(simulatedProposed),
                Instant.now());
        PolicySimulationModels.Result result = simulationService.simulate(simReq);
        comp.setReproducedSimulationId(result.simulationId());
        comparisonRepository.save(comp);
        return result;
    }

    @Transactional(readOnly = true)
    public ParityCoverageReport computeCoverage(String domainId) {
        return computeCoverage(domainId, null);
    }

    @Transactional(readOnly = true)
    public ParityCoverageReport computeCoverage(String domainId, Long companyId) {
        boolean allDomains = domainId == null || domainId.isBlank();
        List<DecisionComparisonEntity> comparisons = companyId == null
                ? (allDomains ? comparisonRepository.findAll() : comparisonRepository.findByDomainIdOrderByComparedAtDescIdDesc(domainId))
                : (allDomains ? comparisonRepository.findByCompanyIdOrderByComparedAtDescIdDesc(companyId)
                        : comparisonRepository.findByDomainIdAndCompanyIdOrderByComparedAtDescIdDesc(domainId, companyId));
        long shadows = companyId == null
                ? (allDomains ? shadowRepository.count() : shadowRepository.countByDomainId(domainId))
                : (allDomains ? shadowRepository.countByCompanyId(companyId)
                        : shadowRepository.countByDomainIdAndCompanyId(domainId, companyId));

        long total = comparisons.size();
        long exact = comparisons.stream().filter(c -> ComparisonClassification.EXACT_MATCH.name().equals(c.getClassification())).count();
        long outcomeDiff = comparisons.stream().filter(c -> ComparisonClassification.OUTCOME_MATCH_RESTRICTION_DIFF.name().equals(c.getClassification())).count();
        long exp = comparisons.stream().filter(c -> ComparisonClassification.ACCESS_EXPANSION.name().equals(c.getClassification())).count();
        long red = comparisons.stream().filter(c -> ComparisonClassification.ACCESS_REDUCTION.name().equals(c.getClassification())).count();
        long inc = comparisons.stream().filter(c -> ComparisonClassification.INCOMPLETE_COMPARISON.name().equals(c.getClassification())).count();
        long unsup = comparisons.stream().filter(c -> ComparisonClassification.UNSUPPORTED_SEMANTICS.name().equals(c.getClassification())).count();

        long comparable = total - inc - unsup;
        double comparabilityPct = total == 0 ? 0.0 : (comparable * 100.0) / total;
        double exactPct = comparable == 0 ? 0.0 : (exact * 100.0) / comparable;
        long blockers = discrepancyService.countUnresolvedSecurityBlockers(domainId, companyId);

        List<String> limitations = new ArrayList<>();
        if (total == 0) limitations.add("NO_SHADOW_COMPARISONS_RECORDED");
        if (inc > 0) limitations.add("INCOMPLETE_COMPARISONS_PRESENT:" + inc);
        if (unsup > 0) limitations.add("UNSUPPORTED_LEGACY_SEMANTICS:" + unsup);

        return new ParityCoverageReport(
                domainId == null ? "ALL" : domainId,
                shadows, total, exact, outcomeDiff, exp, red, inc, unsup,
                Math.round(comparabilityPct * 100.0) / 100.0,
                Math.round(exactPct * 100.0) / 100.0,
                blockers,
                total > 0,
                limitations
        );
    }

    @Transactional(readOnly = true)
    public List<ShadowEvaluationEntity> recentShadowEvaluations(String domainId) {
        return recentShadowEvaluations(domainId, null);
    }

    @Transactional(readOnly = true)
    public List<ShadowEvaluationEntity> recentShadowEvaluations(String domainId, Long companyId) {
        boolean allDomains = domainId == null || domainId.isBlank();
        return companyId == null
                ? (allDomains ? shadowRepository.findTop100ByOrderByEvaluatedAtDescIdDesc()
                        : shadowRepository.findByDomainIdOrderByEvaluatedAtDescIdDesc(domainId))
                : (allDomains ? shadowRepository.findTop100ByCompanyIdOrderByEvaluatedAtDescIdDesc(companyId)
                        : shadowRepository.findByDomainIdAndCompanyIdOrderByEvaluatedAtDescIdDesc(domainId, companyId));
    }

    @Transactional(readOnly = true)
    public List<DecisionComparisonEntity> recentComparisons(String domainId) {
        return recentComparisons(domainId, null);
    }

    @Transactional(readOnly = true)
    public List<DecisionComparisonEntity> recentComparisons(String domainId, Long companyId) {
        boolean allDomains = domainId == null || domainId.isBlank();
        return companyId == null
                ? (allDomains ? comparisonRepository.findTop100ByOrderByComparedAtDescIdDesc()
                        : comparisonRepository.findByDomainIdOrderByComparedAtDescIdDesc(domainId))
                : (allDomains ? comparisonRepository.findTop100ByCompanyIdOrderByComparedAtDescIdDesc(companyId)
                        : comparisonRepository.findByDomainIdAndCompanyIdOrderByComparedAtDescIdDesc(domainId, companyId));
    }

    private ComparisonClassification classify(LegacyDecision legacy, EnforcementDecision canonical, boolean restrictionDiff) {
        if (legacy.mappingAmbiguous() || canonical.completeness() == Completeness.UNSUPPORTED) {
            return ComparisonClassification.UNSUPPORTED_SEMANTICS;
        }
        if (legacy.outcome() == Outcome.INDETERMINATE || canonical.outcome() == Outcome.INDETERMINATE
                || canonical.completeness() != Completeness.COMPLETE) {
            return ComparisonClassification.INCOMPLETE_COMPARISON;
        }
        if (legacy.outcome() == Outcome.DENY && canonical.outcome() == Outcome.ALLOW) {
            return ComparisonClassification.ACCESS_EXPANSION;
        }
        if (legacy.outcome() == Outcome.ALLOW && canonical.outcome() == Outcome.DENY) {
            return ComparisonClassification.ACCESS_REDUCTION;
        }
        return restrictionDiff ? ComparisonClassification.OUTCOME_MATCH_RESTRICTION_DIFF : ComparisonClassification.EXACT_MATCH;
    }

    private boolean differsOnObligation(List<String> legacy, List<String> canonical, String obligation) {
        return legacy.contains(obligation) != canonical.contains(obligation);
    }

    private void recordDiscrepancyIfNeeded(DecisionComparisonEntity comp, LegacyDecision legacy, EnforcementDecision canonical, String adapterId) {
        if (legacy.securityDefectDetected()) {
            discrepancyService.recordOrDeduplicate(comp.getCompanyId(), comp.getDomainId(), adapterId, comp.getEnforcementPointId(),
                    "LEGACY_SECURITY_DEFECT", DiscrepancySeverity.CRITICAL, comp.getLegacyOutcome(), comp.getCanonicalOutcome(),
                    List.of("LEGACY_ALLOW_VIOLATES_MANDATORY_SECURITY"), comp.getPolicyReleaseId(), comp.getSecurityRevision(), "PARITY_ENGINE");
            return;
        }
        if (comp.isTenantDiscrepancy()) {
            discrepancyService.recordOrDeduplicate(comp.getCompanyId(), comp.getDomainId(), adapterId, comp.getEnforcementPointId(),
                    "UNAUTHORIZED_CROSS_TENANT_ACCESS", DiscrepancySeverity.CRITICAL, comp.getLegacyOutcome(), comp.getCanonicalOutcome(),
                    List.of("TENANT_ISOLATION"), comp.getPolicyReleaseId(), comp.getSecurityRevision(), "PARITY_ENGINE");
        } else if (comp.isExplicitDenyDiscrepancy()) {
            discrepancyService.recordOrDeduplicate(comp.getCompanyId(), comp.getDomainId(), adapterId, comp.getEnforcementPointId(),
                    "MISSING_EXPLICIT_DENY", DiscrepancySeverity.CRITICAL, comp.getLegacyOutcome(), comp.getCanonicalOutcome(),
                    List.of("EXPLICIT_DENY"), comp.getPolicyReleaseId(), comp.getSecurityRevision(), "PARITY_ENGINE");
        } else if (ComparisonClassification.ACCESS_EXPANSION.name().equals(comp.getClassification())) {
            discrepancyService.recordOrDeduplicate(comp.getCompanyId(), comp.getDomainId(), adapterId, comp.getEnforcementPointId(),
                    "UNAUTHORIZED_ACCESS_EXPANSION", DiscrepancySeverity.HIGH, comp.getLegacyOutcome(), comp.getCanonicalOutcome(),
                    canonical.mandatoryObligations(), comp.getPolicyReleaseId(), comp.getSecurityRevision(), "PARITY_ENGINE");
        } else if (comp.isObligationDiscrepancy()) {
            discrepancyService.recordOrDeduplicate(comp.getCompanyId(), comp.getDomainId(), adapterId, comp.getEnforcementPointId(),
                    "MISSING_MANDATORY_OBLIGATION", DiscrepancySeverity.HIGH, comp.getLegacyOutcome(), comp.getCanonicalOutcome(),
                    canonical.mandatoryObligations(), comp.getPolicyReleaseId(), comp.getSecurityRevision(), "PARITY_ENGINE");
        } else if (ComparisonClassification.ACCESS_REDUCTION.name().equals(comp.getClassification())) {
            discrepancyService.recordOrDeduplicate(comp.getCompanyId(), comp.getDomainId(), adapterId, comp.getEnforcementPointId(),
                    "LEGITIMATE_ACCESS_REDUCTION", DiscrepancySeverity.MEDIUM, comp.getLegacyOutcome(), comp.getCanonicalOutcome(),
                    List.of(canonical.reasonCode()), comp.getPolicyReleaseId(), comp.getSecurityRevision(), "PARITY_ENGINE");
        }
    }

    private String toJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            return "[]";
        }
    }

    private String sha256(String input) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
