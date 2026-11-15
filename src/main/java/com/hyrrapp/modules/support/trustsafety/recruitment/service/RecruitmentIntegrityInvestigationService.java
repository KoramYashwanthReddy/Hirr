package com.hyrrapp.modules.support.trustsafety.recruitment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface RecruitmentIntegrityInvestigationService {

    RecruitmentInvestigationResponse createRecruitmentInvestigation(CreateRecruitmentInvestigationRequest request, UserPrincipal principal);

    RecruitmentInvestigationResponse getRecruitmentInvestigationById(Long id, UserPrincipal principal);

    RecruitmentInvestigationResponse getRecruitmentInvestigationByReference(String reference, UserPrincipal principal);

    Page<RecruitmentInvestigationResponse> searchRecruitmentInvestigations(String subType, String finalFinding, Long companyId, Long jobId, Pageable pageable, UserPrincipal principal);

    Page<RecruitmentInvestigationResponse> getQueueInvestigations(String queue, Pageable pageable, UserPrincipal principal);

    JobInvestigationContextDto getJobInvestigationContext(Long jobId, UserPrincipal principal);

    CompanyInvestigationContextDto getCompanyInvestigationContext(Long companyId, UserPrincipal principal);

    RecruitmentInvestigationResponse recordInvestigationFinding(Long id, RecordInvestigationFindingRequest request, UserPrincipal principal);

    RelatedInvestigationLinkResponse linkRelatedInvestigation(Long id, LinkRelatedInvestigationRequest request, UserPrincipal principal);

    List<RelatedInvestigationLinkResponse> getRelatedInvestigationLinks(Long id, UserPrincipal principal);

    void removeRelatedInvestigationLink(Long id, Long linkId, UserPrincipal principal);

    RecruitmentDashboardStatsDto getRecruitmentDashboardStats(UserPrincipal principal);
}

