package com.hyrrapp.modules.support.trustsafety.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface TrustSafetyInvestigationService {

    TrustSafetyInvestigationResponse registerInvestigation(RegisterInvestigationRequest request, UserPrincipal principal);

    TrustSafetyInvestigationResponse getInvestigationById(Long id, UserPrincipal principal);

    TrustSafetyInvestigationResponse getInvestigationByReference(String reference, UserPrincipal principal);

    Page<TrustSafetyInvestigationResponse> getQueueInvestigations(String queue, Pageable pageable, UserPrincipal principal);

    Page<TrustSafetyInvestigationResponse> searchInvestigations(String status, String severity, String category, String assignedInvestigatorId, String query, Pageable pageable, UserPrincipal principal);

    TrustSafetyInvestigationResponse assignInvestigator(Long id, AssignInvestigatorRequest request, UserPrincipal principal);

    TrustSafetyInvestigationResponse transitionStatus(Long id, TransitionInvestigationStatusRequest request, UserPrincipal principal);

    TrustSafetyInvestigationResponse escalateInvestigation(Long id, EscalateInvestigationRequest request, UserPrincipal principal);

    TrustSafetyInvestigationResponse closeInvestigation(Long id, CloseInvestigationRequest request, UserPrincipal principal);

    TrustSafetyInvestigationResponse reopenInvestigation(Long id, ReopenInvestigationRequest request, UserPrincipal principal);

    TrustSafetyInvestigationResponse overrideConflict(Long id, OverrideConflictRequest request, UserPrincipal principal);

    InvestigationNoteResponse addNote(Long id, CreateInvestigationNoteRequest request, UserPrincipal principal);

    List<InvestigationNoteResponse> getNotes(Long id, UserPrincipal principal);

    RelatedEntityResponse addRelatedEntity(Long id, AddRelatedEntityRequest request, UserPrincipal principal);

    void removeRelatedEntity(Long id, Long relatedEntityId, UserPrincipal principal);

    List<RelatedEntityResponse> getRelatedEntities(Long id, UserPrincipal principal);

    EvidenceReferenceResponse addEvidenceReference(Long id, AddEvidenceReferenceRequest request, UserPrincipal principal);

    List<EvidenceReferenceResponse> getEvidenceReferences(Long id, UserPrincipal principal);

    List<InvestigationAssignmentResponse> getAssignmentHistory(Long id, UserPrincipal principal);

    List<InvestigationAuditDto> getAuditEvents(Long id, UserPrincipal principal);

    TrustSafetyDashboardStatsDto getDashboardStats(UserPrincipal principal);
}
