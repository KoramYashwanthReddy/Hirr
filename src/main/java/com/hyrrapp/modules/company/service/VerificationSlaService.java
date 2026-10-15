package com.hyrrapp.modules.company.service;

import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.CompanyVerificationCase;
import com.hyrrapp.modules.company.entity.VerificationCaseSlaTracker;

import java.util.List;

public interface VerificationSlaService {

    VerificationCaseSlaTracker initializeOrUpdateCaseSla(CompanyVerificationCase vCase);

    CaseSlaDetailResponse getCaseSla(Long caseId);

    SlaDashboardSummaryResponse getSlaDashboardSummary();

    CaseSlaDetailResponse manualEscalateCase(Long caseId, ManualEscalationRequest request, User actor);

    CaseSlaDetailResponse pauseSla(Long caseId, String reason, User actor);

    CaseSlaDetailResponse resumeSla(Long caseId, User actor);

    void completeSla(Long caseId);

    List<EscalationHistoryDto> getCaseEscalationHistory(Long caseId);

    int evaluateSlaForActiveCases();
}
