package com.hyrrapp.modules.billing.risk;

import com.hyrrapp.modules.billing.risk.dto.RiskAssessmentRequest;
import com.hyrrapp.modules.billing.risk.dto.RiskAssessmentResultDto;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface RiskEvaluationService {

    RiskAssessmentResultDto evaluateRisk(RiskAssessmentRequest request);

    RiskAssessmentResultDto getAssessment(String assessmentId);

    Page<RiskAssessmentResultDto> listAssessments(Pageable pageable, Long billingAccountId, RiskCategory category, RiskDecision decision);
}
