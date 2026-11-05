# Module 30 — Policy Evaluation Contracts

## 1. Overview

Module 30 provides strongly-typed, versioned DTOs and API contracts for evaluating policies, retrieving tenant-wide eligibility summaries, and administering company overrides. These contracts serve both internal Java service-to-service calls and external HTTP/JSON REST clients.

---

## 2. Core Evaluation DTOs

### 2.1 `PolicyEvaluationRequest`

```java
package com.hyrrapp.modules.billing.policy.dto;

import com.hyrrapp.modules.billing.policy.enums.PolicyCategory;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyEvaluationRequest {

    @NotNull(message = "Company ID is required")
    private UUID companyId;

    private UUID userId;

    private String featureKey;

    private String notificationType;

    @NotNull(message = "Policy category is required")
    private PolicyCategory policyCategory;

    private String channel; // IN_APP, EMAIL, SMS, SSE, PUSH
}
```

### 2.2 `PolicyEvaluationResult`

```java
package com.hyrrapp.modules.billing.policy.dto;

import com.hyrrapp.modules.billing.policy.enums.PolicyDecisionOutcome;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyEvaluationResult implements Serializable {

    private boolean permitted;
    private PolicyDecisionOutcome outcome;
    private String reason;
    private Instant evaluatedAt;
    private Integer planVersion;
    private String matchedFeature;
    private boolean essentialBypass;
}
```

### 2.3 `PolicyDecisionOutcome` Enumeration

```java
package com.hyrrapp.modules.billing.policy.enums;

public enum PolicyDecisionOutcome {
    PERMITTED,
    DENIED_SUBSCRIPTION_INACTIVE,
    DENIED_FEATURE_NOT_ENTITLED,
    DENIED_COMPANY_OVERRIDE,
    DENIED_USER_CONSENT,
    DENIED_SUPPRESSION,
    DENIED_DEPENDENCY_FAILURE
}
```

### 2.4 `PolicyCategory` Enumeration

```java
package com.hyrrapp.modules.billing.policy.enums;

public enum PolicyCategory {
    NOTIFICATION_ELIGIBILITY,
    RECOMMENDATION_ELIGIBILITY,
    COMPANY_POLICY,
    FEATURE_AVAILABILITY
}
```

---

## 3. Aggregate Eligibility DTOs

### 3.1 `CompanyEligibilitySummaryDto`

Provides a comprehensive snapshot of a tenant's active plan, subscription state, and all canonical feature entitlements:

```java
package com.hyrrapp.modules.billing.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyEligibilitySummaryDto {

    private UUID companyId;
    private String subscriptionStatus;
    private String planId;
    private String planName;
    private Integer planVersion;
    private Instant periodEnd;
    private boolean autoRenew;

    // Feature details across the 8 canonical recruitment capabilities
    private List<FeatureEligibilityDetailDto> featureDetails;

    // Quick-check boolean flags for frontend UX gating
    private boolean recommendationsEnabled;
    private boolean analyticsEnabled;
    private boolean scorecardsEnabled;
    private boolean offerManagementEnabled;
    private boolean messagingEnabled;
    private boolean advancedScreeningEnabled;
}
```

### 3.2 `FeatureEligibilityDetailDto`

```java
package com.hyrrapp.modules.billing.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class FeatureEligibilityDetailDto {

    private String featureKey;
    private String featureName;
    private boolean entitledByPlan;
    private boolean companyOverrideActive;
    private boolean companyOverrideEnabled;
    private boolean effectiveEligibility;
    private String restrictionReason;
}
```

---

## 4. REST API Endpoint Specifications

All endpoints are hosted under `/api/v1/billing/policies`:

### 4.1 Evaluate Policy Ad-Hoc
- **Endpoint**: `POST /api/v1/billing/policies/evaluate`
- **Request Body**: `PolicyEvaluationRequest`
- **Response**: `200 OK` with `PolicyEvaluationResult`
- **Security**: Requires authenticated user with `COMPANY_ADMIN`, `COMPANY_MEMBER`, or `SUPER_ADMIN`. Cross-tenant evaluation without super-admin privileges returns `403 Forbidden`.

### 4.2 Get Company Eligibility Summary
- **Endpoint**: `GET /api/v1/billing/policies/companies/{companyId}/eligibility`
- **Response**: `200 OK` with `CompanyEligibilitySummaryDto`
- **Security**: Authenticated member of `companyId` or `SUPER_ADMIN`.

### 4.3 List Active Company Overrides
- **Endpoint**: `GET /api/v1/billing/policies/companies/{companyId}/overrides`
- **Response**: `200 OK` with `List<CompanyPolicyOverrideDto>`
- **Security**: `COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN`.

### 4.4 Set or Update Company Override
- **Endpoint**: `PUT /api/v1/billing/policies/companies/{companyId}/overrides`
- **Request Body**: `CompanyPolicyOverrideRequest`
- **Response**: `200 OK` with updated `CompanyPolicyOverrideDto`
- **Security**: `COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN`.
- **Validation**: If `enabled = true` but the feature is not entitled under the active plan, returns `403 Forbidden`.

### 4.5 Remove Company Override
- **Endpoint**: `DELETE /api/v1/billing/policies/companies/{companyId}/overrides/{featureKey}`
- **Query Param**: `category=NOTIFICATION_ELIGIBILITY` (optional, defaults to `FEATURE_AVAILABILITY`)
- **Response**: `204 No Content`
- **Security**: `COMPANY_ADMIN`, `COMPANY_OWNER`, or `SUPER_ADMIN`.

### 4.6 Get Override Audit Logs
- **Endpoint**: `GET /api/v1/billing/policies/companies/{companyId}/audits`
- **Response**: `200 OK` with `List<CompanyPolicyOverrideAuditEntity>`
- **Security**: `COMPANY_OWNER` or `SUPER_ADMIN`.

