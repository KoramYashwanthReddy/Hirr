package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.risk.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.Authentication;

public interface RiskCaseService {

    Page<RiskCaseDto> getReviewQueue(Pageable pageable, RiskCaseStatus status, RiskCategory severity);

    RiskCaseDetailDto getCaseDetails(String caseId);

    RiskCaseDto assignReviewer(String caseId, AssignReviewerRequest request, Authentication auth);

    RiskCaseDto addCaseNotes(String caseId, AddCaseNotesRequest request, Authentication auth);

    RiskCaseDto escalateCase(String caseId, EscalateCaseRequest request, Authentication auth);

    RiskCaseDto resolveCase(String caseId, ResolveCaseRequest request, Authentication auth);

    RiskOverviewMetricsDto getOverviewMetrics();
}
