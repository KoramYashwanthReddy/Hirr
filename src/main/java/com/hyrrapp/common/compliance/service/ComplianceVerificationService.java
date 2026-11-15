package com.hyrrapp.common.compliance.service;

import com.hyrrapp.common.compliance.dto.*;
import com.hyrrapp.modules.auth.security.UserPrincipal;

import java.util.List;
import java.util.Map;

public interface ComplianceVerificationService {

    ComplianceCatalogDto getCatalog();

    ComplianceSummaryDto getSummary();

    List<ComplianceFrameworkDto> getFrameworks(Boolean applicableOnly);

    List<ComplianceRequirementDto> getRequirements(String frameworkId);

    List<ComplianceControlDto> getControls();

    List<ComplianceControlMappingDto> getControlMappings();

    ComplianceAssessmentDto runAssessment(RunAssessmentRequest request, UserPrincipal actor, String ipAddress);

    List<ComplianceAssessmentDto> getAssessments();

    List<ComplianceVerificationResultDto> getVerificationResults(String assessmentId);

    List<ComplianceEvidenceDto> getEvidenceList(String controlId);

    List<ComplianceGapDto> getComplianceGaps(String status, String severity);

    List<ComplianceExceptionDto> getComplianceExceptions(Boolean activeOnly);

    ComplianceExceptionDto createComplianceException(CreateComplianceExceptionRequest request, UserPrincipal actor, String ipAddress);

    Map<String, Object> generateComplianceReport(String frameworkId, String format);
}

