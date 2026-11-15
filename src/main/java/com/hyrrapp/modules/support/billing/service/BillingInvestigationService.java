package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.BillingInvestigationResponse;
import com.hyrrapp.modules.support.billing.dto.CreateBillingInvestigationRequest;
import com.hyrrapp.modules.support.billing.dto.SubscriptionDiagnosticSummaryDto;

import java.util.List;

public interface BillingInvestigationService {

    BillingInvestigationResponse recordInvestigation(Long caseId, CreateBillingInvestigationRequest request, UserPrincipal principal);

    List<BillingInvestigationResponse> getInvestigationsByCase(Long caseId);

    SubscriptionDiagnosticSummaryDto diagnoseSubscription(Long subscriptionId);
}

