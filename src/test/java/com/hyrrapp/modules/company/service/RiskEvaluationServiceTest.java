package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.company.entity.DuplicateCheckStatus;
import com.hyrrapp.modules.company.entity.RiskLevel;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RiskEvaluationServiceTest {

    private RiskEvaluationService riskEvaluationService;

    @BeforeEach
    void setUp() {
        riskEvaluationService = new RiskEvaluationService();
    }

    @Test
    @DisplayName("Low Risk — Clean corporate domain match with complete info")
    void testLowRiskEvaluation() {
        DuplicateCompanyDetectorService.DuplicateCheckResult duplicateResult = DuplicateCompanyDetectorService.DuplicateCheckResult.builder()
                .status(DuplicateCheckStatus.NO_MATCH)
                .matchedDetails("No matching existing organizations found")
                .build();

        RiskEvaluationService.RiskEvaluationResult result = riskEvaluationService.evaluateRisk(
                "john@acme.com",
                "https://acme.com",
                true,
                duplicateResult,
                "+1-555-0199",
                "TAX-123456",
                "REG-998877",
                "Enterprise software solutions provider specializing in AI automation."
        );

        assertEquals(0, result.getScore());
        assertEquals(RiskLevel.LOW, result.getLevel());
        assertTrue(result.getReasons().isEmpty());
    }

    @Test
    @DisplayName("Medium Risk — Webmail email and domain mismatch")
    void testMediumRiskEvaluation() {
        DuplicateCompanyDetectorService.DuplicateCheckResult duplicateResult = DuplicateCompanyDetectorService.DuplicateCheckResult.builder()
                .status(DuplicateCheckStatus.NO_MATCH)
                .build();

        RiskEvaluationService.RiskEvaluationResult result = riskEvaluationService.evaluateRisk(
                "john@gmail.com",
                "https://acme.com",
                false,
                duplicateResult,
                "+1-555-0199",
                "TAX-123456",
                "REG-998877",
                "Enterprise software solutions provider specializing in AI automation."
        );

        assertEquals(25, result.getScore());
        assertEquals(RiskLevel.MEDIUM, result.getLevel());
        assertFalse(result.getReasons().isEmpty());
    }

    @Test
    @DisplayName("High/Critical Risk — Disposable email and confirmed duplicate match")
    void testHighRiskEvaluation() {
        DuplicateCompanyDetectorService.DuplicateCheckResult duplicateResult = DuplicateCompanyDetectorService.DuplicateCheckResult.builder()
                .status(DuplicateCheckStatus.CONFIRMED_MATCH)
                .matchedDetails("Exact match found on Business Registration Number")
                .build();

        RiskEvaluationService.RiskEvaluationResult result = riskEvaluationService.evaluateRisk(
                "user@mailinator.com",
                "https://acme.com",
                false,
                duplicateResult,
                null,
                null,
                null,
                "Brief"
        );

        assertTrue(result.getScore() >= 80);
        assertEquals(RiskLevel.CRITICAL, result.getLevel());
        assertTrue(result.getReasons().size() >= 3);
    }
}
