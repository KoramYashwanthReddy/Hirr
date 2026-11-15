package com.hyrrapp.common.accessibility.service;

import com.hyrrapp.common.accessibility.dto.*;

import java.util.List;

public interface AccessibilityComplianceService {
    AccessibilityCatalogDto getCatalog();
    AccessibilitySummaryDto getSummary();
    List<AccessibilityAuditRuleDto> getAllRules();
    AccessibilityAuditRuleDto getRuleById(String ruleId);
    List<AccessibilityEvaluationDto> getAllEvaluations();
    AccessibilityEvaluationDto getEvaluationById(String evaluationId);
    AccessibilityEvaluationDto runAccessibilityScan(RunAccessibilityScanRequest request, String actor, String actorRole);
    List<AccessibilityIssueDto> getAllIssues(String status, String severity, String wcagCriterion);
    AccessibilityIssueDto getIssueById(String issueId);
    AccessibilityIssueDto createIssue(CreateAccessibilityIssueRequest request, String actor, String actorRole);
    AccessibilityRemediationDto remediateIssue(String issueId, RemediateIssueRequest request, String actor, String actorRole);
    AccessibilityIssueDto verifyIssue(String issueId, VerifyIssueRequest request, String actor, String actorRole);
    AccessibilityUserPreferenceDto getUserPreference(String username);
    AccessibilityUserPreferenceDto saveUserPreference(SaveUserPreferenceRequest request, String actor, String actorRole);
    List<AccessibilityAuditLedgerDto> getAuditLedger();
}
