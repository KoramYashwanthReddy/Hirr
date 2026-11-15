package com.hyrrapp.modules.support.technical.reproduction.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.technical.reproduction.dto.*;

import java.util.List;

public interface BugReproductionService {

    ReproductionReportDto createReproductionReport(CreateReproductionReportRequest request, UserPrincipal principal);

    ReproductionReportDto getReproductionReportById(String reportId);

    List<ReproductionReportDto> getReproductionReportsForCase(String caseId);

    ReproductionReportDto updateReproductionReport(String reportId, UpdateReproductionReportRequest request, UserPrincipal principal);

    ReproductionStepDto addReproductionStep(String reportId, CreateReproductionStepRequest request, UserPrincipal principal);

    ReproductionAttemptDto recordReproductionAttempt(String reportId, RecordReproductionAttemptRequest request, UserPrincipal principal);

    ReproductionReportDto evaluateOutcome(String reportId, String outcome, String verificationNotes, UserPrincipal principal);
}
