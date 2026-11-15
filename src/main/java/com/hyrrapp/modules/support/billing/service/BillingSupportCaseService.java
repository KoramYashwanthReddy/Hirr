package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface BillingSupportCaseService {

    BillingCaseResponse createCase(CreateBillingCaseRequest request, UserPrincipal principal);

    BillingCaseResponse getCaseById(Long id);

    BillingCaseResponse getCaseByCaseId(String caseId);

    Page<BillingCaseResponse> searchCases(String query, String category, String status, String priority,
                                         String specialistId, Long companyId, Long userId, Pageable pageable);

    BillingCaseStatsDto getCaseStats();

    BillingCaseResponse assignCase(Long caseId, AssignBillingCaseRequest request, UserPrincipal principal);

    BillingCaseResponse transitionStatus(Long caseId, TransitionBillingCaseRequest request, UserPrincipal principal);

    BillingCaseResponse resolveCase(Long caseId, ResolveBillingCaseRequest request, UserPrincipal principal);

    BillingCaseResponse reopenCase(Long caseId, ReopenBillingCaseRequest request, UserPrincipal principal);

    List<BillingCaseEventResponse> getCaseEvents(Long caseId);
}

