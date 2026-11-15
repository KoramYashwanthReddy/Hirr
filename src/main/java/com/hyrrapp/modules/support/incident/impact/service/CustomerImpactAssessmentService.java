package com.hyrrapp.modules.support.incident.impact.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.incident.impact.dto.*;

import java.util.List;

public interface CustomerImpactAssessmentService {

    ImpactAssessmentResponse createAssessment(Long incidentId, CreateImpactAssessmentRequest req, UserPrincipal principal);

    ImpactAssessmentResponse getAssessmentByIncidentId(Long incidentId, UserPrincipal principal);

    ImpactAssessmentResponse updateAssessment(Long incidentId, UpdateImpactAssessmentRequest req, UserPrincipal principal);

    ImpactDimensionResponse addDimension(Long incidentId, AddImpactDimensionRequest req, UserPrincipal principal);

    void removeDimension(Long incidentId, Long dimensionId, UserPrincipal principal);

    AffectedCompanyResponse associateCompany(Long incidentId, AssociateAffectedCompanyRequest req, UserPrincipal principal);

    void removeCompany(Long incidentId, Long companyAssociationId, RemoveAffectedCompanyRequest req, UserPrincipal principal);

    ImpactEvidenceResponse attachEvidence(Long incidentId, AttachImpactEvidenceRequest req, UserPrincipal principal);

    ImpactAssessmentResponse verifyAssessment(Long incidentId, VerifyImpactAssessmentRequest req, UserPrincipal principal);

    ImpactAssessmentResponse reopenAssessment(Long incidentId, ReopenImpactAssessmentRequest req, UserPrincipal principal);

    List<AssessmentHistoryResponse> getAssessmentHistory(Long incidentId, UserPrincipal principal);

    ImpactDashboardMetricsResponse getImpactDashboardMetrics(UserPrincipal principal);
}

