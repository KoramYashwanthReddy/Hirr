package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import org.springframework.data.domain.Pageable;

import java.util.List;

/**
 * Enterprise service interface for Company Verification reporting,
 * advanced analytics, and CSV export (Module 27).
 */
public interface VerificationReportingService {

    VerificationAnalyticsResponse getAnalytics(VerificationReportFilter filter, User caller);

    VerificationOverviewReportDto getOverview(VerificationReportFilter filter, User caller);

    List<VerificationTimeSeriesPointDto> getTimeSeries(VerificationReportFilter filter, User caller);

    List<VerificationStatusDistributionDto> getStatusDistribution(VerificationReportFilter filter, User caller);

    List<ReviewerWorkloadReportDto> getReviewerWorkload(VerificationReportFilter filter, User caller);

    VerificationSlaReportDto getSlaReport(VerificationReportFilter filter, User caller);

    DocumentCompletenessReportDto getDocumentCompleteness(VerificationReportFilter filter, User caller);

    PageResponse<VerificationCaseReportItemDto> getDetailedReport(VerificationReportFilter filter, Pageable pageable, User caller);

    byte[] exportCasesCsv(VerificationReportFilter filter, User caller);

    byte[] exportSlaCsv(VerificationReportFilter filter, User caller);

    byte[] exportReviewersCsv(VerificationReportFilter filter, User caller);

    ReportExportResponseDto requestAsyncExport(AsyncReportExportRequest request, User caller);

    byte[] downloadExportArtifact(String exportId, User caller);

    PageResponse<ReportExportResponseDto> listUserExports(User caller, Pageable pageable);
}
