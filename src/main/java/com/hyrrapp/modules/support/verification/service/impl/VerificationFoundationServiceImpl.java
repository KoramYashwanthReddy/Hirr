package com.hyrrapp.modules.support.verification.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.verification.dto.VerificationFoundationDtos;
import com.hyrrapp.modules.support.verification.entity.VerificationRunEntity;
import com.hyrrapp.modules.support.verification.repository.VerificationRunRepository;
import com.hyrrapp.modules.support.verification.service.VerificationFoundationService;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
public class VerificationFoundationServiceImpl implements VerificationFoundationService {
    private final Environment environment;
    private final VerificationRunRepository repository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public VerificationFoundationDtos.Summary assess() {
        List<VerificationFoundationDtos.Check> checks = checks();
        String overall = checks.stream().anyMatch(check -> "BLOCKED".equals(check.status())) ? "BLOCKED"
                : checks.stream().anyMatch(check -> !"PASS".equals(check.status())) ? "PARTIAL" : "PASS";
        Map<String, String> commands = new LinkedHashMap<>();
        commands.put("backend", ".\\mvnw.cmd test-compile");
        commands.put("frontend", "npm.cmd --prefix frontend run build");
        commands.put("postgresql", ".\\mvnw.cmd -Dtest=*Postgres* test");
        commands.put("redis", ".\\mvnw.cmd -Dtest=*Redis* test");
        return new VerificationFoundationDtos.Summary(
                "configuration-only-assessment", activeProfile(), overall, checks, commands, Instant.now(), repository.count());
    }

    @Override
    @Transactional
    public VerificationFoundationDtos.Run executeAssessment(String actor, VerificationFoundationDtos.AssessmentRequest request) {
        Instant started = Instant.now();
        VerificationFoundationDtos.Summary assessment = assess();
        String safeActor = actor == null || actor.isBlank() ? "authenticated-operator" : actor;
        String runId = "verification-" + UUID.randomUUID();
        VerificationRunEntity entity = VerificationRunEntity.builder()
                .runId(runId).environmentId(assessment.environmentId()).profile(assessment.profile())
                .status(assessment.overallStatus()).triggeredBy(safeActor)
                .summary("Configuration-only assessment; no build, integration test, backup restore, or production activation was executed")
                .checksJson(write(assessment.checks())).startedAt(started).completedAt(Instant.now()).build();
        repository.save(entity);
        return toRun(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VerificationFoundationDtos.Run> history() {
        return repository.findTop20ByOrderByStartedAtDesc().stream().map(this::toRun).toList();
    }

    private List<VerificationFoundationDtos.Check> checks() {
        List<VerificationFoundationDtos.Check> checks = new ArrayList<>();
        String profile = activeProfile();
        boolean productionLike = profile.equalsIgnoreCase("prod") || profile.equalsIgnoreCase("production") || profile.equalsIgnoreCase("staging");
        checks.add(new VerificationFoundationDtos.Check("environment-profile", "SAFETY", productionLike ? "BLOCKED" : "UNVERIFIED",
                productionLike ? "Production-like profile cannot be used for an isolated verification run" : "Profile name alone does not establish environment isolation", "Module 03"));
        String databaseUrl = environment.getProperty("spring.datasource.url");
        checks.add(new VerificationFoundationDtos.Check("database-target", "SAFETY", unsafeTarget(databaseUrl) ? "BLOCKED" : "UNVERIFIED",
                unsafeTarget(databaseUrl) ? "Database target is missing or production-like; isolated target review is required" : "Configured database URL has not been independently verified as isolated", "Module 03"));
        addUnverified(checks, "module-implementation", "IMPLEMENTATION", "Module 01-70 implementation coverage requires an evidence-linked inventory");
        addUnverified(checks, "phase-dependencies", "IMPLEMENTATION", "Phase 01-14 dependency and completion evidence has not been assessed");
        addUnverified(checks, "backend-tests", "BACKEND", "No backend test result is attached to this assessment");
        addUnverified(checks, "frontend-build-and-tests", "FRONTEND", "No frontend build and test result is attached to this assessment");
        addUnverified(checks, "api-contracts", "API", "No API contract execution evidence is attached to this assessment");
        addUnverified(checks, "business-domains", "INTEGRATION", "No complete business-domain authorization coverage evidence is attached");
        addUnverified(checks, "role-workflows", "ROLES", "No complete role and workspace execution matrix is attached");
        addUnverified(checks, "database-migrations", "DATABASE", "No isolated PostgreSQL migration result is attached");
        addUnverified(checks, "postgresql-runtime", "DATABASE", "No isolated PostgreSQL integration result is attached");
        addUnverified(checks, "redis-runtime", "CACHE", "No Redis runtime integration result is attached");
        addUnverified(checks, "distributed-processing", "DISTRIBUTED", "No distributed processing and invalidation result is attached");
        addUnverified(checks, "performance-benchmarks", "PERFORMANCE", "No measured latency, throughput, or resource benchmark is attached");
        addUnverified(checks, "operational-recovery", "OPERATIONS", "No incident and recovery drill result is attached");
        addUnverified(checks, "backup-restore", "RECOVERY", "No isolated backup restoration result is attached");
        addUnverified(checks, "migration-rollback", "MIGRATION", "No approved migration and rollback rehearsal result is attached");
        addUnverified(checks, "documentation", "DOCUMENTATION", "No reviewed documentation completeness evidence is attached");
        addUnverified(checks, "deployment-configuration", "DEPLOYMENT", "No isolated deployment configuration and startup result is attached");
        addUnverified(checks, "browser-e2e", "SECURITY", "No browser end-to-end security result is attached");
        checks.add(new VerificationFoundationDtos.Check("production-approval", "APPROVAL", "BLOCKED",
                "No evidence-backed final approval is recorded; production activation remains closed", "Module 70"));
        return checks;
    }

    private String activeProfile() { String[] profiles = environment.getActiveProfiles(); return profiles.length == 0 ? "default" : profiles[0]; }
    private boolean unsafeTarget(String value) { if (value == null || value.isBlank()) return true; String normalized = value.toLowerCase(Locale.ROOT); return normalized.contains("prod") || normalized.contains("production") || normalized.contains("staging"); }
    private void addUnverified(List<VerificationFoundationDtos.Check> checks, String id, String category, String evidence) {
        checks.add(new VerificationFoundationDtos.Check(id, category, "UNVERIFIED", evidence, "Module 70"));
    }
    private String write(Object value) { try { return objectMapper.writeValueAsString(value); } catch (JsonProcessingException e) { throw new IllegalStateException("Verification evidence serialization failed", e); } }
    private VerificationFoundationDtos.Run toRun(VerificationRunEntity entity) { try { return new VerificationFoundationDtos.Run(entity.getRunId(), entity.getEnvironmentId(), entity.getStatus(), entity.getTriggeredBy(), entity.getSummary(), entity.getStartedAt(), entity.getCompletedAt(), objectMapper.readValue(entity.getChecksJson(), new TypeReference<>() { })); } catch (Exception e) { throw new IllegalStateException("Stored verification evidence is unreadable", e); } }
}
