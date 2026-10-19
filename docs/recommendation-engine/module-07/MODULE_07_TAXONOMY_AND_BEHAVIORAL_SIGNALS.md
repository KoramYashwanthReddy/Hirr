# HIRRAPP — RECOMMENDATION ENGINE
# MODULE 07: ACTIVITY TAXONOMY & BEHAVIORAL SIGNAL CONTRACT

## 1. Activity Taxonomy

All activities conform strictly to the validated [RecommendationActivityType](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/enums/RecommendationActivityType.java) enum:

### 1.1 Recommendation Exposure Lifecycle
* `RECOMMENDATION_GENERATED`: Server-side algorithm evaluated and persisted candidate batch.
* `RECOMMENDATION_RETURNED`: Batch included in API response payload.
* `RECOMMENDATION_IMPRESSION`: Item entered visible viewport on client device.

### 1.2 Job Interactions
* `JOB_RECOMMENDATION_CLICKED`: User clicked recommended job card.
* `JOB_VIEWED`: User viewed full job description modal or page.
* `JOB_SAVED`: User saved or bookmarked recommended job.
* `JOB_UNSAVED`: User removed saved job bookmark.
* `JOB_APPLIED`: User submitted job application from recommendation context.
* `JOB_DISMISSED`: User dismissed job from recommendations.

### 1.3 Company Interactions
* `COMPANY_RECOMMENDATION_CLICKED`: User clicked recommended company card.
* `COMPANY_VIEWED`: User visited company profile page.
* `COMPANY_FOLLOWED`: User followed company.
* `COMPANY_UNFOLLOWED`: User unfollowed company.

### 1.4 People & Professional Network Interactions
* `PEOPLE_RECOMMENDATION_CLICKED`: User clicked recommended person card.
* `PROFILE_VIEWED`: User inspected candidate or peer profile.
* `CONNECTION_REQUESTED`: User sent connection invitation.
* `CONNECTION_ACCEPTED`: User accepted connection invitation.

### 1.5 Skill & Career Growth Interactions
* `SKILL_RECOMMENDATION_CLICKED`: User engaged with recommended skill.
* `CAREER_GROWTH_RECOMMENDATION_CLICKED`: User engaged with career path benchmark.
* `LEARNING_RESOURCE_OPENED`: User opened recommended learning module.

### 1.6 Feedback Events
* `RECOMMENDATION_HELPFUL`: Explicit positive feedback.
* `RECOMMENDATION_NOT_HELPFUL`: Explicit negative feedback.
* `RECOMMENDATION_DISMISSED`: Generic dismissal feedback.

---

## 2. Behavioral Signal Extraction Contract

Module 07 introduces [RecommendationActivitySignalService](file:///d:/Projects/Full%20Stack/Java/careertrack-backend/careertrack-backend/src/main/java/com/hyrrapp/modules/recommendation/service/RecommendationActivitySignalService.java) to provide validated behavioral signals to downstream modules:

```java
public interface RecommendationActivitySignalService {
    List<Long> getInteractedTargetIds(Long userId, RecommendationCategory category, Collection<RecommendationActivityType> types, LocalDateTime since);
    List<Long> getPositiveSignalTargetIds(Long userId, RecommendationCategory category, LocalDateTime since);
    List<Long> getNegativeSignalTargetIds(Long userId, RecommendationCategory category, LocalDateTime since);
    Map<String, Long> getCategoryInteractionCounts(Long userId, LocalDateTime since);
    RecommendationSignalSummaryDto getSignalSummary(UserPrincipal principal);
}
```

### Signal Categorization Rules:
* **Positive Signals (`isPositiveSignal() == true`)**:
  Clicks, detailed views, saves, applies, follows, connections, and helpful ratings. These reinforce candidate/job matching affinity in Module 08.
* **Negative Signals (`isNegativeSignal() == true`)**:
  Dismissals, unsaves, unfollows, and unhelpful feedback. The service automatically unions activity dismissals with explicit `RecommendationFeedback` records to guarantee comprehensive suppression.
* **Neutral Signals**:
  `RECOMMENDATION_IMPRESSION`. Used exclusively for exposure tracking, CTR calculation, and freshness decay without penalizing items the user simply scrolled past.
