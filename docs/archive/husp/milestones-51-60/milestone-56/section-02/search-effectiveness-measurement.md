# Module 56 — Search Effectiveness Measurement

## 1. Defining Meaningful Search Interactions
In recruitment applications, search effectiveness cannot be evaluated purely through clicks:
- **Click-Through Is Not Conversion**: A recruiter clicking a candidate profile does not mean the candidate is qualified, hired, or interviewed.
- **Immediate Bounce vs Deep Inspection**: A selection followed by immediate return to search within 3 seconds suggests an irrelevant result.
- **Refinement Following Selection**: A user refining their query after viewing 3 profiles suggests that the initial results were partially relevant but lacked specific criteria.

---

## 2. Interaction Metrics & Business Boundaries

| Metric | Calculation | What It Indicates | What It Does NOT Indicate |
|---|---|---|---|
| **Result Interaction Rate** | $\frac{\text{Interactions}}{\text{Total Searches}} \times 100\%$ | Search result engagement | Hiring success or offer acceptance |
| **Zero-Result Rate** | $\frac{\text{Zero Results}}{\text{Total Searches}} \times 100\%$ | Search catalog coverage & filter strictness | Service downtime or API errors |
| **Refinement Rate** | $\frac{\text{Refinements}}{\text{Total Searches}} \times 100\%$ | Initial query accuracy & precision | User dissatisfaction (refinements are normal) |
| **Feedback Ratio** | $\frac{\text{Positive Feedback}}{\text{Total Feedback}} \times 100\%$ | Subjective user satisfaction | Statistical ranking benchmark |

---

## 3. Ethical Safeguards Against Recruiter Surveillance
HUSP search analytics explicitly prohibits tracking individual recruiter performance metrics (e.g., searches per hour, time spent per resume). All metrics are aggregated at the tenant level (`tenantId`) and domain level (`job`, `candidate`) to improve search technology, not to monitor employee productivity.

