package com.hyrrapp.modules.billing.service;

import com.hyrrapp.modules.billing.dto.contract.RecruitmentEntitlementEvaluationContractDto;

public interface RecruitmentEntitlementEvaluationService {

    RecruitmentEntitlementEvaluationContractDto evaluateCompanyEntitlements(Long companyId);

    void invalidateTenantCache(Long companyId);

    void invalidateAllCaches();
}

