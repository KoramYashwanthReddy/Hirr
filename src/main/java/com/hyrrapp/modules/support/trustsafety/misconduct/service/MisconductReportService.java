package com.hyrrapp.modules.support.trustsafety.misconduct.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.misconduct.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface MisconductReportService {

    UserVisibleReportResponse submitReport(SubmitMisconductReportRequest request, UserPrincipal principal);

    Page<UserVisibleReportResponse> getMyReports(UserPrincipal principal, Pageable pageable);

    UserVisibleReportResponse getMyReportByReference(String reportReference, UserPrincipal principal);

    UserVisibleReportResponse getMyReportById(Long reportId, UserPrincipal principal);

    ReportInfoRequestResponse respondToInfoRequest(Long reportId, Long requestId, RespondToInfoRequest request, UserPrincipal principal);
}
