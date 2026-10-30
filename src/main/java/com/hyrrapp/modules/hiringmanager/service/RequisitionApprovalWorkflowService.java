package com.hyrrapp.modules.hiringmanager.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.hiringmanager.dto.*;
import com.hyrrapp.modules.hiringmanager.entity.JobRequisition;

import java.util.List;

public interface RequisitionApprovalWorkflowService {

    void initializeStagesForRequisition(JobRequisition requisition, RequisitionCreateRequest request, Long companyId, UserPrincipal principal);

    List<RequisitionApprovalStageDto> getStagesForRequisition(Long requisitionId, Long companyId, UserPrincipal principal);

    RequisitionResponse approveStage(Long requisitionId, Integer stageOrder, String notes, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse rejectStage(Long requisitionId, Integer stageOrder, String reason, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse requestChangesStage(Long requisitionId, Integer stageOrder, String feedback, Long companyId, UserPrincipal principal, Long version);

    RequisitionHeadcountSummaryDto getHeadcountSummary(Long requisitionId, Long companyId, UserPrincipal principal);

    RequisitionResponse closeRequisition(Long requisitionId, String reason, Long companyId, UserPrincipal principal, Long version);

    List<CompanyRequisitionWorkflowTemplateDto> getWorkflowTemplates(Long companyId, UserPrincipal principal);

    CompanyRequisitionWorkflowTemplateDto createOrUpdateWorkflowTemplate(CompanyRequisitionWorkflowTemplateDto dto, Long companyId, UserPrincipal principal);
}

