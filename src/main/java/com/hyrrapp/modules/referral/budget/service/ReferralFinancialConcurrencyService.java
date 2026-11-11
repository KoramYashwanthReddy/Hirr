package com.hyrrapp.modules.referral.budget.service;

import com.hyrrapp.modules.referral.budget.dto.ReferralConcurrencyDiagnosticsDto;

import java.util.function.Supplier;

public interface ReferralFinancialConcurrencyService {

    <T> T executeWithOptimisticRetry(String resourceType, String resourceKey, Supplier<T> operation, int maxRetries);

    ReferralConcurrencyDiagnosticsDto getDiagnostics();

    void resetDiagnostics();
}

