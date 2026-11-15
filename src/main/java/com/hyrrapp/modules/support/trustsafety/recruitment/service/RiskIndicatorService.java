package com.hyrrapp.modules.support.trustsafety.recruitment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.GenerateRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.ReviewRiskIndicatorRequest;
import com.hyrrapp.modules.support.trustsafety.recruitment.dto.RiskIndicatorResponse;

import java.util.List;

public interface RiskIndicatorService {

    RiskIndicatorResponse generateRiskIndicator(Long investigationId, GenerateRiskIndicatorRequest request, UserPrincipal principal);

    List<RiskIndicatorResponse> getIndicatorsByInvestigationId(Long investigationId, UserPrincipal principal);

    RiskIndicatorResponse reviewRiskIndicator(Long investigationId, Long indicatorId, ReviewRiskIndicatorRequest request, UserPrincipal principal);
}

