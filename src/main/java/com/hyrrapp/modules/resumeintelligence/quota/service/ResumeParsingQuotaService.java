package com.hyrrapp.modules.resumeintelligence.quota.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.quota.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface ResumeParsingQuotaService {

    ResumeParsingEntitlementDto getEntitlement(UserPrincipal principal);

    ResumeParsingUsageSummaryDto getUsageSummary(UserPrincipal principal);

    Page<ResumeParsingUsageOperationDto> getUsageHistory(UserPrincipal principal, Pageable pageable);

    ResumeParsingUsageOperationDto getUsageOperationById(UserPrincipal principal, Long usageId);

    ReserveQuotaResponse reserveQuota(UserPrincipal principal, ReserveQuotaRequest request);

    void commitReservation(String jobKey);

    void releaseReservation(String jobKey, String reason);

    void handleSubscriptionChange(Long userId);
}

