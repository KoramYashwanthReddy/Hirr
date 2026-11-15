package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.BillingEscalationResponse;
import com.hyrrapp.modules.support.billing.dto.CreateBillingEscalationRequest;
import com.hyrrapp.modules.support.billing.dto.ResolveBillingEscalationRequest;

import java.util.List;

public interface BillingEscalationService {

    BillingEscalationResponse escalateCase(Long caseId, CreateBillingEscalationRequest request, UserPrincipal principal);

    BillingEscalationResponse resolveEscalation(Long escalationId, ResolveBillingEscalationRequest request, UserPrincipal principal);

    List<BillingEscalationResponse> getEscalationsByCase(Long caseId);
}

