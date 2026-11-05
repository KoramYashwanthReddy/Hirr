# HUSP Module 62 — Structured Query Model

## 1. Overview of the Model Contract

The structured query model provides the formal contract through which search interpretations are represented in memory and communicated across service boundaries and API responses.

---

## 2. Java DTO Definitions

### 2.1 `DeterministicQueryInterpretationDto`

```java
package com.hyrrapp.search.naturallanguage;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DeterministicQueryInterpretationDto implements Serializable {

    private String rawQuery;
    private SearchIntentType intent;
    private InterpretationConfidenceState confidenceState;

    @Builder.Default
    private List<String> extractedTitles = new ArrayList<>();

    @Builder.Default
    private List<String> extractedSkills = new ArrayList<>();

    @Builder.Default
    private List<String> extractedLocations = new ArrayList<>();

    @Builder.Default
    private List<String> extractedWorkModes = new ArrayList<>();

    @Builder.Default
    private List<String> extractedSeniority = new ArrayList<>();

    @Builder.Default
    private List<String> extractedEducation = new ArrayList<>();

    private ExperienceConditionDto experienceCondition;
    private String compiledBooleanQuery;
    private String userFacingSummary;

    @Builder.Default
    private List<String> matchedRules = new ArrayList<>();
}
```

### 2.2 `ExperienceConditionDto`

```java
package com.hyrrapp.search.naturallanguage;

import java.io.Serializable;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExperienceConditionDto implements Serializable {
    private ExperienceOperator operator;
    private Integer minYears;
    private Integer maxYears;
    private String rawExpression;
}
```

---

## 3. JSON Serialization Schema

A typical serialized interpretation response:

```json
{
  "rawQuery": "Find senior Java developers with more than 5 years of experience in Hyderabad",
  "intent": "CANDIDATE_DISCOVERY",
  "confidenceState": "EXACT_MATCH",
  "extractedTitles": [
    "Java Developer"
  ],
  "extractedSkills": [
    "Java"
  ],
  "extractedLocations": [
    "Hyderabad"
  ],
  "extractedWorkModes": [],
  "extractedSeniority": [
    "Senior"
  ],
  "extractedEducation": [],
  "experienceCondition": {
    "operator": "GREATER_THAN",
    "minYears": 5,
    "maxYears": null,
    "rawExpression": "more than 5 years of experience"
  },
  "compiledBooleanQuery": "\"Java Developer\" AND Java",
  "userFacingSummary": "Showing candidates with skill Java, title Java Developer, experience > 5 yrs, in Hyderabad",
  "matchedRules": [
    "INTENT_RULE: CANDIDATE_DISCOVERY",
    "SENIORITY_RULE: Senior",
    "TITLE_RULE: Java Developer",
    "SKILL_RULE: Java",
    "EXPERIENCE_RULE: > 5 yrs",
    "LOCATION_RULE: Hyderabad"
  ]
}
```

This model is included directly in `GlobalSearchResponse` and `UnifiedSearchResponse` under the `interpretation` property.

