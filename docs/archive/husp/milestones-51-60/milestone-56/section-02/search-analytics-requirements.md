# Module 56 — Search Analytics Requirements

## 1. Executive Objectives
The primary purpose of search analytics in HirrApp is to evaluate search effectiveness, identify zero-result problem domains, and understand user refinement patterns—without conducting user surveillance or compromising sensitive recruitment information.

---

## 2. Analytics Categories and Key Performance Indicators

```mermaid
flowchart TD
    UserQuery[Search Request Executed] --> EventDispatcher{Non-Disruptive Event Dispatch}
    EventDispatcher --> UsageAnalytics[Search Usage & Volume Analytics]
    EventDispatcher --> EffectivenessAnalytics[Search Effectiveness Analytics]
    EventDispatcher --> FeedbackPipeline[Explicit Search Quality Feedback]

    subgraph Usage [Search Usage Dimensions]
        UsageAnalytics --> VolByDomain[Volume by Domain: job, candidate, company]
        UsageAnalytics --> VolByRole[Volume by Role: Recruiter, Candidate, Admin]
        UsageAnalytics --> LatencyDist[Latency Distribution: p50, p95]
    end

    subgraph Effectiveness [Search Effectiveness Metrics]
        EffectivenessAnalytics --> ZeroResultRate[Zero-Result Search Rate %]
        EffectivenessAnalytics --> RefinementRate[Search Refinement Rate %]
        EffectivenessAnalytics --> InteractionRate[Result Selection / Click Rate %]
    end

    subgraph Feedback [Quality Feedback Dimensions]
        FeedbackPipeline --> Relevant[Relevant Results]
        FeedbackPipeline --> Irrelevant[Irrelevant Results]
        FeedbackPipeline --> MissingExpected[Missing Expected Results]
    end
```

---

## 3. Core Measurement Dimensions

1. **Zero-Result Rate**:
   $$\text{Zero-Result Rate} = \frac{\sum \text{Zero-Result Search Events}}{\sum \text{Total Search Events}} \times 100\%$$
   *Purpose*: Identifies taxonomy gaps, missing synonym dictionaries, or overly restrictive default filters.
2. **Search Refinement Rate**:
   $$\text{Refinement Rate} = \frac{\sum \text{Refinement Events}}{\sum \text{Total Search Events}} \times 100\%$$
   *Purpose*: Measures how frequently users must modify query terms or filter facets within a short time window.
3. **Result Selection / Interaction Rate**:
   $$\text{Interaction Rate} = \frac{\sum \text{Result Selection Events}}{\sum \text{Total Search Events}} \times 100\%$$
   *Purpose*: Measures whether returned search results engage users without conflating clicks with hiring success.
4. **Structured User Feedback**:
   - Captures recruiter and applicant sentiment via closed, structured categories (e.g. `RELEVANT_RESULTS`, `NO_USEFUL_RESULTS`).

