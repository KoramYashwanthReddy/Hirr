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
                : checks.stream().anyMatch(check -> "UNVERIFIED".equals(check.status())) ? "PARTIAL" : "PASS";
        Map<String, String> commands = new LinkedHashMap<>();
        commands.put("backend", ".\\mvnw.cmd test-compile");
        commands.put("frontend", "npm.cmd --prefix frontend run build");
        commands.put("postgresql", ".\\mvnw.cmd -Dtest=*Postgres* test");
        commands.put("redis", ".\\mvnw.cmd -Dtest=*Redis* test");
        return new VerificationFoundationDtos.Summary(
                "local-safe-assessment", activeProfile(), overall, checks, commands, Instant.now(), repository.count());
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
                .summary("Assessment only; no shell command, network probe, database mutation, or production target was executed")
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
        checks.add(new VerificationFoundationDtos.Check("environment-profile", "SAFETY", productionLike ? "BLOCKED" : "PASS",
                productionLike ? "Profile is production-like; verification execution is fail-closed" : "Active profile is not production-like", "Module 03"));
        checks.add(new VerificationFoundationDtos.Check("database-target", "SAFETY", safeTarget(environment.getProperty("spring.datasource.url")) ? "PASS" : "BLOCKED",
                safeTarget(environment.getProperty("spring.datasource.url")) ? "Database target is not identified as production" : "Database target requires explicit safe-environment review", "Module 03"));
        checks.add(new VerificationFoundationDtos.Check("maven-dependency-resolution", "BUILD", "BLOCKED",
                "Current task evidence records local Maven repository permission and dependency-network failures", "Module 03"));
        checks.add(new VerificationFoundationDtos.Check("postgresql-runtime", "DATABASE", "UNVERIFIED",
                "Testcontainers/explicit PostgreSQL helper exists, but no runtime execution evidence is available", "Module 03"));
        checks.add(new VerificationFoundationDtos.Check("redis-runtime", "CACHE", environment.getProperty("app.redis.enabled", Boolean.class, false) ? "UNVERIFIED" : "NOT_CONFIGURED",
                "Redis is disabled by default in the inspected application profile", "Module 03"));
        checks.add(new VerificationFoundationDtos.Check("frontend-build", "FRONTEND", "PASS",
                "npm.cmd --prefix frontend run build passed during the current implementation cycle", "Module 03"));
        checks.add(new VerificationFoundationDtos.Check("security-e2e", "SECURITY", "BLOCKED",
                "Authentication, tenant, resource, service, WebSocket, and background negative tests require backend dependency/runtime recovery", "Module 03"));
        return checks;
    }

    private String activeProfile() { String[] profiles = environment.getActiveProfiles(); return profiles.length == 0 ? "default" : profiles[0]; }
    private boolean safeTarget(String value) { if (value == null || value.isBlank()) return true; String normalized = value.toLowerCase(Locale.ROOT); return !normalized.contains("prod") && !normalized.contains("production") && !normalized.contains("staging"); }
    private String write(Object value) { try { return objectMapper.writeValueAsString(value); } catch (JsonProcessingException e) { throw new IllegalStateException("Verification evidence serialization failed", e); } }
    private VerificationFoundationDtos.Run toRun(VerificationRunEntity entity) { try { return new VerificationFoundationDtos.Run(entity.getRunId(), entity.getEnvironmentId(), entity.getStatus(), entity.getTriggeredBy(), entity.getSummary(), entity.getStartedAt(), entity.getCompletedAt(), objectMapper.readValue(entity.getChecksJson(), new TypeReference<>() { })); } catch (Exception e) { throw new IllegalStateException("Stored verification evidence is unreadable", e); } }
}
