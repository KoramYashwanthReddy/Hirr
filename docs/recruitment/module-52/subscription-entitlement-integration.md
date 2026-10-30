# Module 52 — Subscription & Entitlement Integration

## 1. Centralized Feature Matrix

In full adherence to HirrApp architecture, subscription capabilities and limits are managed via `FeatureEntitlementMatrixService`.

The following feature codes are registered for candidate interview preparation:

| Feature Code | Name | Audience | Tier Availability |
|--------------|------|----------|-------------------|
| `CANDIDATE_INTERVIEW_PREP` | Interview Preparation & Practice Tracker | Candidate | `FREE`, `PRO`, `PREMIUM` |
| `CANDIDATE_INTERVIEW_PREP_ADVANCED` | Advanced Interview Preparation & Resource Bookmarking | Candidate | `PRO`, `PREMIUM` |

---

## 2. Tier Limits & Gating Matrix

| Capability | Free Tier | Pro / Premium Tier |
|------------|-----------|--------------------|
| **Core Workspace Access** | Yes | Yes |
| **Max Active Prep Plans** | 10 Active Plans | Unlimited (`-1`) |
| **Interactive Checklists** | Full Support | Full Support |
| **Practice Session Tracker** | Full Support | Full Support |
| **Resource Library Browsing** | Full Support | Full Support |
| **Resource Bookmarking** | Gated (Prompts Upgrade) | Enabled |
| **System Templates** | All 4 System Templates | All System Templates |
| **Custom Candidate Templates** | Gated | Enabled |
| **Confidential Private Notes** | Full Support | Full Support |

---

## 3. Enforcement Logic in Service Layer

```java
PrepEntitlementDto entitlements = getEntitlements(candidate);
if (entitlements.getMaxActivePlans() != -1 && entitlements.getActivePlansCount() >= entitlements.getMaxActivePlans()) {
    throw new BadRequestException("You have reached the maximum of " + entitlements.getMaxActivePlans()
            + " active preparation plans for your current plan. Complete existing plans or upgrade to Pro.");
}
```

When bookmarking a guide:
```java
PrepEntitlementDto entitlements = getEntitlements(candidate);
if (!entitlements.isBookmarkingAllowed()) {
    throw new BadRequestException("Resource bookmarking is available on Pro and Premium subscription plans.");
}
```

All boundary conditions are proven through unit tests in `CandidateInterviewPrepTest.java` and `module52-interview-prep.test.mjs`.

