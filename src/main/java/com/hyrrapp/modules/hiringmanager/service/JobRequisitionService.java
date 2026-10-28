package com.hyrrapp.modules.hiringmanager.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.hiringmanager.dto.*;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface JobRequisitionService {

    RequisitionDashboardDto getDashboard(Long companyId, Long hiringManagerId, UserPrincipal principal);

    PageResponse<RequisitionResponse> searchRequisitions(
            Long companyId,
            Long hiringManagerId,
            Boolean myOnly,
            String query,
            String status,
            String department,
            String priority,
            Pageable pageable,
            UserPrincipal principal);

    RequisitionResponse getRequisitionById(Long id, Long companyId, UserPrincipal principal);

    RequisitionResponse createRequisition(RequisitionCreateRequest request, Long companyId, UserPrincipal principal);

    RequisitionResponse updateDraftRequisition(Long id, RequisitionUpdateRequest request, Long companyId, UserPrincipal principal);

    RequisitionResponse submitRequisition(Long id, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse resubmitRequisition(Long id, RequisitionUpdateRequest request, Long companyId, UserPrincipal principal);

    RequisitionResponse startReview(Long id, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse approveRequisition(Long id, String notes, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse rejectRequisition(Long id, String reason, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse requestChanges(Long id, String feedback, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse cancelRequisition(Long id, String reason, Long companyId, UserPrincipal principal, Long version);

    RequisitionResponse convertToJobPosting(Long id, Long companyId, UserPrincipal principal, Boolean publishImmediately);

    List<RequisitionAuditDto> getRequisitionAudits(Long id, Long companyId, UserPrincipal principal);
}
