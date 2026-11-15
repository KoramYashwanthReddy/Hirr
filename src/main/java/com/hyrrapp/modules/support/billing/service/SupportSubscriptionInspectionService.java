package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.SubscriptionInspectionResponse;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SupportSubscriptionInspectionService {

    SubscriptionInspectionResponse inspectSubscription(Long subscriptionId, UserPrincipal principal);

    SubscriptionInspectionResponse inspectSubscriptionByCompany(Long companyId, UserPrincipal principal);

    Page<SubscriptionInspectionResponse> listSubscriptions(String status, Long companyId, String query, Pageable pageable, UserPrincipal principal);
}
