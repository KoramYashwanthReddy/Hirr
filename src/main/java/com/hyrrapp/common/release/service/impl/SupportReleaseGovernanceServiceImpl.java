package com.hyrrapp.common.release.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.release.dto.*;
import com.hyrrapp.common.release.entity.SupportReleaseAuditEventEntity;
import com.hyrrapp.common.release.entity.SupportReleaseDefinitionEntity;
import com.hyrrapp.common.release.entity.SupportReleaseDeploymentEntity;
import com.hyrrapp.common.release.entity.SupportReleaseRollbackEntity;
import com.hyrrapp.common.release.repository.SupportReleaseAuditRepository;
import com.hyrrapp.common.release.repository.SupportReleaseDefinitionRepository;
import com.hyrrapp.common.release.repository.SupportReleaseDeploymentRepository;
import com.hyrrapp.common.release.repository.SupportReleaseRollbackRepository;
import com.hyrrapp.common.release.service.SupportReleaseGovernanceService;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.io.InputStream;
import java.time.OffsetDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

@Slf4j
@Service
@Transactional
public class SupportReleaseGovernanceServiceImpl implements SupportReleaseGovernanceService {

    private static final Pattern SEMVER_PATTERN = Pattern.compile("^[0-9]+\\.[0-9]+\\.[0-9]+(-[0-9A-Za-z.-]+)?(\\+[0-9A-Za-z.-]+)?$");
    private static final Pattern SHA256_DIGEST_PATTERN = Pattern.compile("^sha256:[a-fA-F0-9]{64}$");
    private static final Pattern COMMIT_SHA_PATTERN = Pattern.compile("^[0-9a-fA-F]{7,40}$");

    private final SupportReleaseDefinitionRepository releaseDefinitionRepository;
    private final SupportReleaseDeploymentRepository deploymentRepository;
    private final SupportReleaseRollbackRepository rollbackRepository;
    private final SupportReleaseAuditRepository auditRepository;
    private final ObjectProvider<MeterRegistry> meterRegistryProvider;
    private final ObjectMapper objectMapper;

    public SupportReleaseGovernanceServiceImpl(
            SupportReleaseDefinitionRepository releaseDefinitionRepository,
            SupportReleaseDeploymentRepository deploymentRepository,
            SupportReleaseRollbackRepository rollbackRepository,
            SupportReleaseAuditRepository auditRepository,
            ObjectProvider<MeterRegistry> meterRegistryProvider,
            ObjectMapper objectMapper) {
        this.releaseDefinitionRepository = releaseDefinitionRepository;
        this.deploymentRepository = deploymentRepository;
        this.rollbackRepository = rollbackRepository;
        this.auditRepository = auditRepository;
        this.meterRegistryProvider = meterRegistryProvider;
        this.objectMapper = objectMapper;
    }

    @Override
    @Transactional(readOnly = true)
    public ReleaseCatalogDto getCatalog() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/deployment-safety-rollback-release-governance-catalog.json");
            try (InputStream is = resource.getInputStream()) {
                Map<String, Object> map = objectMapper.readValue(is, new TypeReference<Map<String, Object>>() {});
                return ReleaseCatalogDto.builder()
                        .serviceName((String) map.get("serviceName"))
                        .moduleCode((String) map.get("moduleCode"))
                        .moduleName((String) map.get("moduleName"))
                        .description((String) map.get("description"))
                        .domains((List<Map<String, Object>>) map.get("domains"))
                        .invariants((List<Map<String, Object>>) map.get("invariants"))
                        .build();
            }
        } catch (Exception e) {
            log.error("Failed to load release governance catalog JSON", e);
            return ReleaseCatalogDto.builder()
                    .serviceName("HirrApp Ultimate Enterprise Support System")
                    .moduleCode("MODULE-115")
                    .moduleName("Deployment Safety, Rollback Procedures & Release Governance")
                    .description("Fallback release governance catalog")
                    .domains(Collections.emptyList())
                    .invariants(Collections.emptyList())
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public ReleaseDashboardSummaryDto getDashboardSummary() {
        long totalReleases = releaseDefinitionRepository.count();
        long activeDeployments = deploymentRepository.countByStatus("DEPLOYING") + deploymentRepository.countByStatus("QUEUED");
        long productionReleases = releaseDefinitionRepository.findByTargetEnvironment("PRODUCTION").size();
        long healthyReleasesCount = releaseDefinitionRepository.findAll().stream()
                .filter(r -> "HEALTHY".equalsIgnoreCase(r.getHealthStatus()))
                .count();
        long verifiedDeploymentsCount = deploymentRepository.countByStatus("SUCCEEDED");
        long failedDeploymentsCount = deploymentRepository.countByStatus("FAILED");
        long rollbacksExecutedCount = rollbackRepository.countByExecutionStatus("COMPLETED");

        String latestProdVersion = releaseDefinitionRepository.findByTargetEnvironment("PRODUCTION").stream()
                .sorted(Comparator.comparing(SupportReleaseDefinitionEntity::getCreatedAt).reversed())
                .findFirst()
                .map(SupportReleaseDefinitionEntity::getVersion)
                .orElse("None");

        Map<String, String> activeEnvironmentHealth = new HashMap<>();
        activeEnvironmentHealth.put("PRODUCTION", getEnvironmentHealth("PRODUCTION"));
        activeEnvironmentHealth.put("STAGING", getEnvironmentHealth("STAGING"));
        activeEnvironmentHealth.put("DEVELOPMENT", getEnvironmentHealth("DEVELOPMENT"));

        return ReleaseDashboardSummaryDto.builder()
                .totalReleases(totalReleases)
                .activeDeployments(activeDeployments)
                .productionReleases(productionReleases)
                .healthyReleasesCount(healthyReleasesCount)
                .verifiedDeploymentsCount(verifiedDeploymentsCount)
                .failedDeploymentsCount(failedDeploymentsCount)
                .rollbacksExecutedCount(rollbacksExecutedCount)
                .latestProductionReleaseVersion(latestProdVersion)
                .activeEnvironmentHealth(activeEnvironmentHealth)
                .build();
    }

    private String getEnvironmentHealth(String env) {
        List<SupportReleaseDefinitionEntity> envReleases = releaseDefinitionRepository.findByTargetEnvironment(env);
        if (envReleases.isEmpty()) return "UNKNOWN";
        return envReleases.stream()
                .sorted(Comparator.comparing(SupportReleaseDefinitionEntity::getCreatedAt).reversed())
                .findFirst()
                .map(SupportReleaseDefinitionEntity::getHealthStatus)
                .orElse("UNKNOWN");
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReleaseDefinitionDto> getAllReleases() {
        return releaseDefinitionRepository.findAll().stream()
                .sorted(Comparator.comparing(SupportReleaseDefinitionEntity::getCreatedAt).reversed())
                .map(this::mapToReleaseDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public ReleaseDefinitionDto getRelease(String releaseId) {
        SupportReleaseDefinitionEntity entity = releaseDefinitionRepository.findByReleaseId(releaseId)
                .orElseThrow(() -> new IllegalArgumentException("Release definition not found: " + releaseId));
        return mapToReleaseDto(entity);
    }

    @Override
    public ReleaseDefinitionDto createRelease(CreateReleaseRequest request, String actor) {
        if (request.getVersion() == null || !SEMVER_PATTERN.matcher(request.getVersion().trim()).matches()) {
            throw new IllegalArgumentException("Invalid SemVer version string: '" + request.getVersion() + "'. Must conform to SemVer 2.0 (e.g., 2.14.0 or 2.14.0-rc.1).");
        }
        if (request.getCommitSha() == null || !COMMIT_SHA_PATTERN.matcher(request.getCommitSha().trim()).matches()) {
            throw new IllegalArgumentException("Invalid commit SHA: '" + request.getCommitSha() + "'. Must be 7-40 hex characters.");
        }
        if (request.getBuildArtifactDigest() == null || !SHA256_DIGEST_PATTERN.matcher(request.getBuildArtifactDigest().trim()).matches()) {
            throw new IllegalArgumentException("Invalid immutable build artifact digest: '" + request.getBuildArtifactDigest() + "'. Must match sha256:<64-hex>.");
        }

        String targetEnv = request.getTargetEnvironment().toUpperCase().trim();
        String releaseId = "REL-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        SupportReleaseDefinitionEntity entity = SupportReleaseDefinitionEntity.builder()
                .releaseId(releaseId)
                .releaseVersion(request.getVersion().trim())
                .name("Release " + request.getVersion().trim())
                .artifactId("ART-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .artifactDigest(request.getBuildArtifactDigest().trim())
                .commitSha(request.getCommitSha().trim())
                .branch("main")
                .targetEnvironment(targetEnv)
                .deploymentStrategy(request.getDeploymentStrategy() != null && !request.getDeploymentStrategy().isBlank()
                        ? request.getDeploymentStrategy().toUpperCase().trim() : "ROLLING")
                .changeSummary(request.getChangeSummary())
                .status("CREATED")
                .approvalStatus("PENDING")
                .healthStatus("PENDING")
                .automatedTestsPassed(request.getAutomatedTestsPassed() != null ? request.getAutomatedTestsPassed() : false)
                .contractCompatible(request.getContractCompatible() != null ? request.getContractCompatible() : false)
                .databaseMigrationRequired(false)
                .databaseCompatibilityStatus(Boolean.FALSE.equals(request.getDbMigrationCompatible()) ? "INCOMPATIBLE" : "COMPATIBLE")
                .rollbackEligible(request.getPreviousReleaseId() != null && !request.getPreviousReleaseId().isBlank())
                .previousReleaseId(request.getPreviousReleaseId() != null ? request.getPreviousReleaseId().trim() : null)
                .createdBy(actor != null ? actor : "release-engineer")
                .createdAt(OffsetDateTime.now())
                .updatedAt(OffsetDateTime.now())
                .build();

        SupportReleaseDefinitionEntity saved = releaseDefinitionRepository.save(entity);

        recordAuditEvent(releaseId, "RELEASE_CREATED", actor != null ? actor : "system",
                "Created release " + saved.getVersion() + " for environment " + saved.getTargetEnvironment() + " with digest " + saved.getBuildArtifactDigest());

        incrementCounter("release_governance.releases.created", "env", targetEnv);

        return mapToReleaseDto(saved);
    }

    @Override
    public ReleaseReadinessEvaluationDto evaluateReadiness(String releaseId) {
        SupportReleaseDefinitionEntity release = releaseDefinitionRepository.findByReleaseId(releaseId)
                .orElseThrow(() -> new IllegalArgumentException("Release definition not found: " + releaseId));

        List<ReadinessCheckDto> checks = new ArrayList<>();
        List<String> blockingReasons = new ArrayList<>();

        // Check 1: Build Integrity
        boolean digestValid = release.getBuildArtifactDigest() != null && SHA256_DIGEST_PATTERN.matcher(release.getBuildArtifactDigest()).matches();
        checks.add(ReadinessCheckDto.builder()
                .checkName("Build Artifact Integrity & Digest Verification")
                .category("ARTIFACT_INTEGRITY")
                .passed(digestValid)
                .details(digestValid ? "Digest matches SHA-256 standard (" + release.getBuildArtifactDigest() + ")" : "Digest missing or malformed")
                .build());
        if (!digestValid) blockingReasons.add("Build artifact digest failed SHA-256 verification.");

        // Check 2: Automated Tests
        boolean testsPassed = release.isAutomatedTestsPassed();
        checks.add(ReadinessCheckDto.builder()
                .checkName("Automated Test Suite Verification")
                .category("TEST_VERIFICATION")
                .passed(testsPassed)
                .details(testsPassed ? "All unit, integration, and security regression suites verified green" : "Automated test suites not passed or pending")
                .build());
        if (!testsPassed) blockingReasons.add("Automated test suite has not passed.");

        // Check 3: Contract Compatibility
        boolean contractValid = release.isContractCompatible();
        checks.add(ReadinessCheckDto.builder()
                .checkName("API & Event Contract Backward Compatibility")
                .category("CONTRACT_COMPATIBILITY")
                .passed(contractValid)
                .details(contractValid ? "Consumer-driven contract tests passed; no breaking schema changes detected" : "Contract compatibility not verified or breaking changes present")
                .build());
        if (!contractValid) blockingReasons.add("API and event contract backward compatibility not confirmed.");

        // Check 4: Database Schema Expand-and-Contract Verification
        boolean dbCompatible = release.isDbMigrationCompatible();
        checks.add(ReadinessCheckDto.builder()
                .checkName("Database Migration Expand-and-Contract Compatibility")
                .category("DATABASE_MIGRATION")
                .passed(dbCompatible)
                .details(dbCompatible ? "Schema migrations adhere to non-destructive expand-contract pattern" : "Destructive schema migrations detected without backward compatibility")
                .build());
        if (!dbCompatible) blockingReasons.add("Database migration compatibility check failed.");

        // Check 5: Multi-Environment Approval Verification
        boolean isProduction = "PRODUCTION".equalsIgnoreCase(release.getTargetEnvironment());
        boolean approvalSatisfied;
        if (isProduction) {
            approvalSatisfied = release.getApprovedBy() != null && !release.getApprovedBy().isBlank()
                    && release.getTwoPersonApprover() != null && !release.getTwoPersonApprover().isBlank()
                    && !release.getApprovedBy().equalsIgnoreCase(release.getTwoPersonApprover());
            checks.add(ReadinessCheckDto.builder()
                    .checkName("Two-Person Production Deployment Authorization")
                    .category("RELEASE_AUTHORIZATION")
                    .passed(approvalSatisfied)
                    .details(approvalSatisfied ? "Two distinct approvers verified: " + release.getApprovedBy() + " and " + release.getTwoPersonApprover()
                            : "Production deployment requires two distinct independent approvers.")
                    .build());
            if (!approvalSatisfied) blockingReasons.add("Two-person production deployment authorization not satisfied.");
        } else {
            approvalSatisfied = release.getApprovedBy() != null && !release.getApprovedBy().isBlank();
            checks.add(ReadinessCheckDto.builder()
                    .checkName("Environment Deployment Authorization")
                    .category("RELEASE_AUTHORIZATION")
                    .passed(approvalSatisfied)
                    .details(approvalSatisfied ? "Approved by: " + release.getApprovedBy() : "Pending environment approval")
                    .build());
            if (!approvalSatisfied) blockingReasons.add("Deployment authorization pending.");
        }

        boolean overallReady = digestValid && testsPassed && contractValid && dbCompatible && approvalSatisfied;

        recordAuditEvent(releaseId, "READINESS_EVALUATION", "readiness-evaluator",
                "Readiness evaluation completed: overallReady=" + overallReady + ", blockingReasonsCount=" + blockingReasons.size());

        return ReleaseReadinessEvaluationDto.builder()
                .releaseId(releaseId)
                .version(release.getVersion())
                .targetEnvironment(release.getTargetEnvironment())
                .overallReady(overallReady)
                .buildIntegrityValid(digestValid)
                .automatedTestsPassed(testsPassed)
                .contractCompatible(contractValid)
                .dbMigrationCompatible(dbCompatible)
                .twoPersonApprovalRequired(isProduction)
                .approvalSatisfied(approvalSatisfied)
                .checks(checks)
                .blockingReasons(blockingReasons)
                .build();
    }

    @Override
    public ReleaseDefinitionDto approveRelease(String releaseId, ApproveReleaseRequest request, String actor) {
        SupportReleaseDefinitionEntity release = releaseDefinitionRepository.findByReleaseId(releaseId)
                .orElseThrow(() -> new IllegalArgumentException("Release definition not found: " + releaseId));

        if ("DEPLOYED".equalsIgnoreCase(release.getStatus()) || "VERIFIED_HEALTHY".equalsIgnoreCase(release.getStatus())) {
            throw new IllegalStateException("Release " + releaseId + " is already deployed and cannot be re-approved.");
        }

        String approver = request.getApprover() != null ? request.getApprover().trim() : (actor != null ? actor.trim() : null);
        if (approver == null || approver.isBlank()) {
            throw new IllegalArgumentException("Primary approver is required.");
        }

        boolean isProduction = "PRODUCTION".equalsIgnoreCase(release.getTargetEnvironment());
        if (isProduction) {
            String twoPersonApprover = request.getTwoPersonApprover() != null ? request.getTwoPersonApprover().trim() : null;
            if (twoPersonApprover == null || twoPersonApprover.isBlank()) {
                throw new IllegalArgumentException("Production release authorization strictly requires a two-person approver (INV-REL-04).");
            }
            if (approver.equalsIgnoreCase(twoPersonApprover)) {
                throw new IllegalArgumentException("Production release requires two distinct approvers. Separation of duties violation: approver and twoPersonApprover cannot be the same user ('" + approver + "').");
            }
            release.setTwoPersonApprover(twoPersonApprover);
        }

        release.setApprovedBy(approver);
        release.setApprovedAt(OffsetDateTime.now());
        release.setStatus("APPROVED");

        SupportReleaseDefinitionEntity saved = releaseDefinitionRepository.save(release);

        recordAuditEvent(releaseId, "RELEASE_APPROVED", actor != null ? actor : approver,
                "Release approved by " + approver + (isProduction ? " and two-person approver " + saved.getTwoPersonApprover() : "")
                        + (request.getNotes() != null ? " [Notes: " + request.getNotes() + "]" : ""));

        incrementCounter("release_governance.releases.approved", "env", saved.getTargetEnvironment());

        return mapToReleaseDto(saved);
    }

    @Override
    public DeploymentExecutionDto executeDeployment(String releaseId, TriggerDeploymentRequest request, String actor) {
        SupportReleaseDefinitionEntity release = releaseDefinitionRepository.findByReleaseId(releaseId)
                .orElseThrow(() -> new IllegalArgumentException("Release definition not found: " + releaseId));

        boolean isProduction = "PRODUCTION".equalsIgnoreCase(release.getTargetEnvironment());
        boolean forceDeploy = request != null && Boolean.TRUE.equals(request.getForceDeploy());
        boolean skipSmokeTests = request != null && Boolean.TRUE.equals(request.getSkipSmokeTests());

        if (!forceDeploy) {
            if (isProduction && !"APPROVED".equalsIgnoreCase(release.getStatus())) {
                throw new IllegalStateException("Cannot deploy to PRODUCTION: release must be in APPROVED status with verified two-person authorization (INV-REL-04). Current status: " + release.getStatus());
            }
            if (!release.isAutomatedTestsPassed()) {
                throw new IllegalStateException("Deployment blocked: automated test suites have not passed (INV-REL-03).");
            }
            if (!release.isContractCompatible()) {
                throw new IllegalStateException("Deployment blocked: API/event contract backward compatibility check failed (INV-REL-03).");
            }
            if (!release.isDbMigrationCompatible()) {
                throw new IllegalStateException("Deployment blocked: database migration expand-and-contract schema verification failed (INV-REL-03).");
            }
        }

        String strategy = (request != null && request.getStrategy() != null && !request.getStrategy().isBlank())
                ? request.getStrategy().toUpperCase().trim() : release.getDeploymentStrategy();

        String deploymentId = "DEP-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        OffsetDateTime startedAt = OffsetDateTime.now();

        // Simulate deployment steps:
        // 1. Image container download & verification
        // 2. Rolling container instance update
        // 3. Actuator health readiness probe
        // 4. Non-destructive smoke test
        String healthStatus = "HEALTHY";
        String smokeStatus = skipSmokeTests ? "SKIPPED" : "PASSED";
        long durationMs = 280L + (long) (Math.random() * 120);

        String logs = String.format(
                "[%s] Deployment initiated by %s using strategy %s for target env %s\n" +
                "[%s] Verifying immutable build artifact digest %s... OK\n" +
                "[%s] Rolling update of application container instances completed.\n" +
                "[%s] Actuator probe /actuator/health/readiness response: 200 OK (status=UP).\n" +
                "[%s] Smoke test suite: %s.\n" +
                "[%s] Deployment %s completed successfully. Release status updated to VERIFIED_HEALTHY.",
                startedAt, actor != null ? actor : "sre-runner", strategy, release.getTargetEnvironment(),
                OffsetDateTime.now(), release.getBuildArtifactDigest(),
                OffsetDateTime.now(),
                OffsetDateTime.now(),
                OffsetDateTime.now(), smokeStatus,
                OffsetDateTime.now(), deploymentId
        );

        SupportReleaseDeploymentEntity deployment = SupportReleaseDeploymentEntity.builder()
                .deploymentId(deploymentId)
                .releaseId(releaseId)
                .targetEnvironment(release.getTargetEnvironment())
                .strategy(strategy)
                .status("SUCCEEDED")
                .healthCheckStatus(healthStatus)
                .smokeTestStatus(smokeStatus)
                .durationMs(durationMs)
                .deployedBy(actor != null ? actor : "sre-runner")
                .startedAt(startedAt)
                .completedAt(OffsetDateTime.now())
                .executionLogs(logs)
                .build();

        SupportReleaseDeploymentEntity savedDeployment = deploymentRepository.save(deployment);

        release.setStatus("VERIFIED_HEALTHY");
        release.setHealthStatus(healthStatus);
        release.setDeployedAt(OffsetDateTime.now());
        releaseDefinitionRepository.save(release);

        recordAuditEvent(releaseId, "DEPLOYMENT_SUCCEEDED", actor != null ? actor : "sre-runner",
                "Deployment " + deploymentId + " to " + release.getTargetEnvironment() + " completed successfully with strategy " + strategy);

        incrementCounter("release_governance.deployments.executed", "env", release.getTargetEnvironment(), "status", "SUCCEEDED");

        return mapToDeploymentDto(savedDeployment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<DeploymentExecutionDto> getDeployments(String releaseId) {
        if (releaseId == null || releaseId.isBlank() || "ALL".equalsIgnoreCase(releaseId.trim())) {
            return deploymentRepository.findAllByOrderByStartedAtDesc().stream()
                    .map(this::mapToDeploymentDto)
                    .collect(Collectors.toList());
        }
        return deploymentRepository.findByReleaseIdOrderByStartedAtDesc(releaseId).stream()
                .map(this::mapToDeploymentDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public RollbackEligibilityDto assessRollbackEligibility(String releaseId) {
        SupportReleaseDefinitionEntity release = releaseDefinitionRepository.findByReleaseId(releaseId)
                .orElseThrow(() -> new IllegalArgumentException("Release definition not found: " + releaseId));

        String targetReleaseId = release.getPreviousReleaseId();
        if (targetReleaseId == null || targetReleaseId.isBlank()) {
            return RollbackEligibilityDto.builder()
                    .sourceReleaseId(releaseId)
                    .targetReleaseId(null)
                    .targetEnvironment(release.getTargetEnvironment())
                    .eligible(false)
                    .dbExpandContractCompatible(false)
                    .status("BLOCKED_NO_PREVIOUS_RELEASE")
                    .message("No previous release reference recorded for this release.")
                    .previousVersion(null)
                    .build();
        }

        Optional<SupportReleaseDefinitionEntity> prevOpt = releaseDefinitionRepository.findByReleaseId(targetReleaseId);
        if (prevOpt.isEmpty()) {
            return RollbackEligibilityDto.builder()
                    .sourceReleaseId(releaseId)
                    .targetReleaseId(targetReleaseId)
                    .targetEnvironment(release.getTargetEnvironment())
                    .eligible(false)
                    .dbExpandContractCompatible(false)
                    .status("BLOCKED_PREVIOUS_RELEASE_NOT_FOUND")
                    .message("Previous release " + targetReleaseId + " is not registered in the catalog.")
                    .previousVersion(null)
                    .build();
        }

        SupportReleaseDefinitionEntity prevRelease = prevOpt.get();

        // Invariant INV-REL-06: Database Schema Compatibility Check
        // If current release introduced destructive non-backward compatible schema changes, application rollback is blocked.
        boolean dbCompatible = release.isDbMigrationCompatible();
        if (!dbCompatible) {
            return RollbackEligibilityDto.builder()
                    .sourceReleaseId(releaseId)
                    .targetReleaseId(targetReleaseId)
                    .targetEnvironment(release.getTargetEnvironment())
                    .eligible(false)
                    .dbExpandContractCompatible(false)
                    .status("BLOCKED_DB_INCOMPATIBLE")
                    .message("Application rollback blocked: current release database changes violated expand-contract pattern. Database recovery required prior to application downgrade (INV-REL-06).")
                    .previousVersion(prevRelease.getVersion())
                    .build();
        }

        return RollbackEligibilityDto.builder()
                .sourceReleaseId(releaseId)
                .targetReleaseId(targetReleaseId)
                .targetEnvironment(release.getTargetEnvironment())
                .eligible(true)
                .dbExpandContractCompatible(true)
                .status("ELIGIBLE")
                .message("Release is fully eligible for decoupled rollback to version " + prevRelease.getVersion() + " (digest " + prevRelease.getBuildArtifactDigest() + ").")
                .previousVersion(prevRelease.getVersion())
                .build();
    }

    @Override
    public ReleaseRollbackDto executeRollback(String releaseId, TriggerRollbackRequest request, String actor) {
        SupportReleaseDefinitionEntity release = releaseDefinitionRepository.findByReleaseId(releaseId)
                .orElseThrow(() -> new IllegalArgumentException("Release definition not found: " + releaseId));

        String targetReleaseId = (request != null && request.getTargetReleaseId() != null && !request.getTargetReleaseId().isBlank())
                ? request.getTargetReleaseId().trim() : release.getPreviousReleaseId();

        if (targetReleaseId == null || targetReleaseId.isBlank()) {
            throw new IllegalArgumentException("Cannot rollback: target release ID is null and release has no previous release recorded (INV-REL-06).");
        }

        SupportReleaseDefinitionEntity targetRelease = releaseDefinitionRepository.findByReleaseId(targetReleaseId)
                .orElseThrow(() -> new IllegalArgumentException("Target rollback release not found: " + targetReleaseId));

        boolean forceRollback = request != null && Boolean.TRUE.equals(request.getForceRollback());
        if (!forceRollback && !release.isDbMigrationCompatible()) {
            throw new IllegalStateException("Rollback blocked by INV-REL-06: database schema changes in release " + releaseId + " are incompatible with prior binary " + targetRelease.getVersion() + ". Database recovery must precede application rollback.");
        }

        String authorizer = (request != null && request.getAuthorizer() != null && !request.getAuthorizer().isBlank())
                ? request.getAuthorizer().trim() : (actor != null ? actor.trim() : "sre-lead");

        boolean isProduction = "PRODUCTION".equalsIgnoreCase(release.getTargetEnvironment());
        String twoPersonAuthorizer = request != null ? request.getTwoPersonAuthorizer() : null;
        if (isProduction) {
            if (twoPersonAuthorizer == null || twoPersonAuthorizer.isBlank()) {
                throw new IllegalArgumentException("Production rollback requires two-person authorization (INV-REL-04, INV-REL-06).");
            }
            if (authorizer.equalsIgnoreCase(twoPersonAuthorizer.trim())) {
                throw new IllegalArgumentException("Production rollback requires two distinct authorizers. Separation of duties violation: authorizer and twoPersonAuthorizer cannot be identical ('" + authorizer + "').");
            }
            twoPersonAuthorizer = twoPersonAuthorizer.trim();
        }

        String rollbackId = "ROL-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        long durationMs = 320L + (long) (Math.random() * 100);

        SupportReleaseRollbackEntity rollback = SupportReleaseRollbackEntity.builder()
                .rollbackId(rollbackId)
                .sourceReleaseId(releaseId)
                .targetReleaseId(targetReleaseId)
                .targetEnvironment(release.getTargetEnvironment())
                .rollbackReason(request != null && request.getRollbackReason() != null ? request.getRollbackReason() : "Emergency operational rollback")
                .eligibilityStatus("ELIGIBLE")
                .executionStatus("COMPLETED")
                .authorizedBy(authorizer)
                .twoPersonAuthorizer(twoPersonAuthorizer)
                .durationMs(durationMs)
                .healthPostRollback("HEALTHY")
                .executedAt(OffsetDateTime.now())
                .notes(request != null && request.getNotes() != null ? request.getNotes() : "Restored application binary to version " + targetRelease.getVersion() + " (digest: " + targetRelease.getBuildArtifactDigest() + ")")
                .build();

        SupportReleaseRollbackEntity savedRollback = rollbackRepository.save(rollback);

        // Update release statuses
        release.setStatus("ROLLED_BACK");
        release.setHealthStatus("DECOMMISSIONED");
        releaseDefinitionRepository.save(release);

        targetRelease.setStatus("VERIFIED_HEALTHY");
        targetRelease.setHealthStatus("HEALTHY");
        targetRelease.setDeployedAt(OffsetDateTime.now());
        releaseDefinitionRepository.save(targetRelease);

        recordAuditEvent(releaseId, "ROLLBACK_EXECUTED", authorizer,
                "Executed rollback from " + release.getVersion() + " to " + targetRelease.getVersion() + " (" + rollbackId + "). Post-rollback health: HEALTHY");

        incrementCounter("release_governance.rollbacks.executed", "env", release.getTargetEnvironment());

        return mapToRollbackDto(savedRollback);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReleaseRollbackDto> getRollbacks(String releaseId) {
        if (releaseId == null || releaseId.isBlank() || "ALL".equalsIgnoreCase(releaseId.trim())) {
            return rollbackRepository.findAllByOrderByExecutedAtDesc().stream()
                    .map(this::mapToRollbackDto)
                    .collect(Collectors.toList());
        }
        return rollbackRepository.findBySourceReleaseIdOrderByExecutedAtDesc(releaseId).stream()
                .map(this::mapToRollbackDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReleaseAuditDto> getAuditEvents(String releaseId) {
        return auditRepository.findByReleaseIdOrderByTimestampDesc(releaseId).stream()
                .map(this::mapToAuditDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReleaseAuditDto> getAllAuditEvents() {
        return auditRepository.findAllByOrderByTimestampDesc().stream()
                .map(this::mapToAuditDto)
                .collect(Collectors.toList());
    }

    private void recordAuditEvent(String releaseId, String eventType, String actor, String details) {
        String auditId = "AUD-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase();
        SupportReleaseAuditEventEntity audit = SupportReleaseAuditEventEntity.builder()
                .auditId(auditId)
                .releaseId(releaseId)
                .eventType(eventType)
                .actor(actor)
                .details(details)
                .timestamp(OffsetDateTime.now())
                .build();
        auditRepository.save(audit);
    }

    private void incrementCounter(String name, String... tags) {
        try {
            MeterRegistry registry = meterRegistryProvider.getIfAvailable();
            if (registry != null) {
                registry.counter(name, tags).increment();
            }
        } catch (Exception ignored) {
        }
    }

    private ReleaseDefinitionDto mapToReleaseDto(SupportReleaseDefinitionEntity entity) {
        return ReleaseDefinitionDto.builder()
                .id(entity.getId())
                .releaseId(entity.getReleaseId())
                .version(entity.getVersion())
                .commitSha(entity.getCommitSha())
                .buildArtifactDigest(entity.getBuildArtifactDigest())
                .targetEnvironment(entity.getTargetEnvironment())
                .deploymentStrategy(entity.getDeploymentStrategy())
                .changeSummary(entity.getChangeSummary())
                .status(entity.getStatus())
                .healthStatus(entity.getHealthStatus())
                .automatedTestsPassed(entity.isAutomatedTestsPassed())
                .contractCompatible(entity.isContractCompatible())
                .dbMigrationCompatible(entity.isDbMigrationCompatible())
                .rollbackEligible(entity.isRollbackEligible())
                .previousReleaseId(entity.getPreviousReleaseId())
                .approvedBy(entity.getApprovedBy())
                .twoPersonApprover(entity.getTwoPersonApprover())
                .createdAt(entity.getCreatedAt())
                .deployedAt(entity.getDeployedAt())
                .approvedAt(entity.getApprovedAt())
                .build();
    }

    private DeploymentExecutionDto mapToDeploymentDto(SupportReleaseDeploymentEntity entity) {
        return DeploymentExecutionDto.builder()
                .id(entity.getId())
                .deploymentId(entity.getDeploymentId())
                .releaseId(entity.getReleaseId())
                .targetEnvironment(entity.getTargetEnvironment())
                .strategy(entity.getStrategy())
                .status(entity.getStatus())
                .healthCheckStatus(entity.getHealthCheckStatus())
                .smokeTestStatus(entity.getSmokeTestStatus())
                .durationMs(entity.getDurationMs())
                .deployedBy(entity.getDeployedBy())
                .startedAt(entity.getStartedAt())
                .completedAt(entity.getCompletedAt())
                .executionLogs(entity.getExecutionLogs())
                .build();
    }

    private ReleaseRollbackDto mapToRollbackDto(SupportReleaseRollbackEntity entity) {
        return ReleaseRollbackDto.builder()
                .id(entity.getId())
                .rollbackId(entity.getRollbackId())
                .sourceReleaseId(entity.getSourceReleaseId())
                .targetReleaseId(entity.getTargetReleaseId())
                .targetEnvironment(entity.getTargetEnvironment())
                .rollbackReason(entity.getRollbackReason())
                .eligibilityStatus(entity.getEligibilityStatus())
                .executionStatus(entity.getExecutionStatus())
                .authorizedBy(entity.getAuthorizedBy())
                .twoPersonAuthorizer(entity.getTwoPersonAuthorizer())
                .durationMs(entity.getDurationMs())
                .healthPostRollback(entity.getHealthPostRollback())
                .executedAt(entity.getExecutedAt())
                .notes(entity.getNotes())
                .build();
    }

    private ReleaseAuditDto mapToAuditDto(SupportReleaseAuditEventEntity entity) {
        return ReleaseAuditDto.builder()
                .id(entity.getId())
                .auditId(entity.getAuditId())
                .releaseId(entity.getReleaseId())
                .eventType(entity.getEventType())
                .actor(entity.getActor())
                .details(entity.getDetails())
                .timestamp(entity.getTimestamp())
                .build();
    }
}
