package com.hyrrapp.modules.support.trustsafety.misconduct.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MisconductTriageService {

    MisconductDashboardStatsDto getDashboardStats();

    Page<MisconductReportTriageResponse> getQueueReports(String queue, Pageable pageable);

    MisconductReportTriageResponse getReportDetails(Long reportId, UserPrincipal principal);

    MisconductReportTriageResponse recordTriageDecision(Long reportId, RecordTriageDecisionRequest request, UserPrincipal principal);

    MisconductReportTriageResponse assignReport(Long reportId, AssignReportRequest request, UserPrincipal principal);

    MisconductReportTriageResponse escalateReport(Long reportId, EscalateReportRequest request, UserPrincipal principal);

    MisconductReportTriageResponse linkInvestigation(Long reportId, LinkInvestigationRequest request, UserPrincipal principal);

    MisconductReportTriageResponse closeReport(Long reportId, CloseReportRequest request, UserPrincipal principal);

    ReportInfoRequestResponse requestAdditionalInfo(Long reportId, CreateReportInfoRequest request, UserPrincipal principal);

    ReportNoteResponse addInternalNote(Long reportId, AddReportNoteRequest request, UserPrincipal principal);
}
