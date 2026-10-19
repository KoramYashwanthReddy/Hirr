package com.hyrrapp.modules.billing.entitlement;

import com.hyrrapp.modules.billing.dto.*;
import org.springframework.security.core.Authentication;

import java.util.List;

public interface EntitlementEvaluationService {

    boolean hasCapability(Long billingAccountId, String featureCode);

    long getNumericLimit(Long billingAccountId, String featureCode);

    void enforceFeatureAccess(Long billingAccountId, String featureCode);

    void enforceQuota(Long billingAccountId, String featureCode, long currentUsage);

    AccountEntitlementsSummaryDto getAccountSummary(Long billingAccountId);

    AccountEntitlementsSummaryDto getTenantSummary(Long billingAccountId, Long companyId, Authentication auth);

    EntitlementDecisionDto evaluate(Long billingAccountId, String featureCode, Authentication auth);

    EntitlementDecisionDto evaluateWithQuota(Long billingAccountId, String featureCode, long currentUsage, Authentication auth);

    EntitlementDecisionDto evaluateForTenant(Long billingAccountId, Long companyId, String featureCode, Long currentUsage, Authentication auth);

    EntitlementOverrideDto createOverride(CreateEntitlementOverrideRequest request, String grantedBy);

    void revokeOverride(Long overrideId, String actorEmail);

    List<SubscriptionEntitlementDto> getSubscriptionEntitlements(Long subscriptionId);

    List<EntitlementOverrideDto> getAccountOverrides(Long billingAccountId);

    List<EntitlementDefinitionDto> getCatalog();

    EntitlementDefinitionDto createOrUpdateDefinition(CreateEntitlementDefinitionRequest request, String actor);

    List<EntitlementEvaluationAuditEntity> getEvaluationAudits(Long billingAccountId);
}
