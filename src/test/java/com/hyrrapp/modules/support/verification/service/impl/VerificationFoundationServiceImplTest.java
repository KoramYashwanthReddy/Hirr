package com.hyrrapp.modules.support.verification.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.verification.dto.VerificationFoundationDtos;
import com.hyrrapp.modules.support.verification.entity.VerificationRunEntity;
import com.hyrrapp.modules.support.verification.repository.VerificationRunRepository;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.util.HashSet;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class VerificationFoundationServiceImplTest {
    @Test
    void assessmentDoesNotTurnConfigurationOrPreviousBuildClaimsIntoPassingEvidence() {
        VerificationRunRepository repository = mock(VerificationRunRepository.class);
        MockEnvironment environment = new MockEnvironment()
                .withProperty("spring.datasource.url", "jdbc:postgresql://localhost:5433/isolated_iam");
        var service = new VerificationFoundationServiceImpl(environment, repository, new ObjectMapper());

        var assessment = service.assess();

        assertEquals("BLOCKED", assessment.overallStatus());
        assertEquals("configuration-only-assessment", assessment.environmentId());
        assertEquals(assessment.checks().size(), assessment.checks().stream()
                .map(VerificationFoundationDtos.Check::checkId).collect(java.util.stream.Collectors.toCollection(HashSet::new)).size());
        assertTrue(assessment.checks().stream().noneMatch(check -> "PASS".equals(check.status())));
        assertEquals("UNVERIFIED", status(assessment, "frontend-build-and-tests"));
        assertEquals("UNVERIFIED", status(assessment, "postgresql-runtime"));
        assertEquals("UNVERIFIED", status(assessment, "database-target"));
        assertEquals("BLOCKED", status(assessment, "production-approval"));
    }

    @Test
    void productionLikeProfileAndMissingDatabaseTargetFailClosed() {
        VerificationRunRepository repository = mock(VerificationRunRepository.class);
        MockEnvironment environment = new MockEnvironment();
        environment.setActiveProfiles("prod");
        var service = new VerificationFoundationServiceImpl(environment, repository, new ObjectMapper());

        var assessment = service.assess();

        assertEquals("BLOCKED", status(assessment, "environment-profile"));
        assertEquals("BLOCKED", status(assessment, "database-target"));
    }

    @Test
    void persistedAssessmentIsLabeledAsConfigurationOnly() {
        VerificationRunRepository repository = mock(VerificationRunRepository.class);
        when(repository.save(any(VerificationRunEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));
        var service = new VerificationFoundationServiceImpl(new MockEnvironment(), repository, new ObjectMapper());

        var run = service.executeAssessment("operator", new VerificationFoundationDtos.AssessmentRequest("review"));

        assertEquals("BLOCKED", run.status());
        assertTrue(run.summary().contains("Configuration-only assessment"));
        assertTrue(run.checks().stream().noneMatch(check -> "PASS".equals(check.status())));
        verify(repository).save(any(VerificationRunEntity.class));
    }

    private String status(VerificationFoundationDtos.Summary summary, String checkId) {
        return summary.checks().stream().filter(check -> checkId.equals(check.checkId()))
                .findFirst().orElseThrow().status();
    }
}
