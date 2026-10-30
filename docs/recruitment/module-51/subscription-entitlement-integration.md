# Module 51 — Subscription & Entitlement Integration

## 1. Centralized Feature Matrix

In adherence to HirrApp architectural guidelines, subscription entitlements are not hardcoded with plan checks (e.g. `user.getPlan().equals("PRO")`), but are centrally configured through `FeatureEntitlementMatrixService`.

The following feature codes are defined and registered:

| Feature Code | Name | Scope | Tier Availability |
|--------------|------|-------|-------------------|
| `CANDIDATE_APPLICATION_PLANNER` | Candidate Application Planner | Candidate Workspace | `FREE`, `PRO`, `PREMIUM` |
| `CANDIDATE_PLANNER_ADVANCED` | Advanced Planner (Unlimited Tasks & Custom Reminders) | Candidate Workspace | `PRO`, `PREMIUM` |

---

## 2. Tier Limits & Behavioral Matrix

| Capability | Free Tier | Pro / Enterprise Tier |
|------------|-----------|------------------------|
| **Core Planner Access** | Yes | Yes |
| **Max Active Tasks** | 50 Active Tasks | Unlimited (`-1`) |
| **Priority Levels** | All (`LOW`, `NORMAL`, `HIGH`, `URGENT`) | All |
| **Standard Reminder Offsets** | 1 Hour, 1 Day, Same Time | 1 Hour, 1 Day, Same Time |
| **Custom Minute/Hour Reminders** | Blocked with upgrade prompt | Enabled |
| **Linked Interviews & Notes** | Enabled | Enabled |

---

## 3. Enforcement Logic

When creating a new task:
```java
PlannerEntitlementDto entitlement = getEntitlements(user);
if (entitlement.getMaxActiveTasks() != -1) {
    long activeCount = taskRepository.countActiveTasks(user.getId());
    if (activeCount >= entitlement.getMaxActiveTasks()) {
        throw new BadRequestException("You have reached the maximum of " + entitlement.getMaxActiveTasks()
            + " active planner tasks for your current plan. Complete existing tasks or upgrade to Pro.");
    }
}
```

When scheduling a custom reminder offset:
```java
if (request.getCustomMinutesBefore() != null && !entitlement.isCustomReminderHoursAllowed()) {
    throw new BadRequestException("Custom reminder intervals require a Pro or Premium candidate subscription.");
}
```

All boundary conditions are validated by automated unit tests in `CandidateApplicationPlannerTest` and `module51-candidate-planner.test.mjs`.

