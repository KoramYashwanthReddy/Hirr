# Hiring Funnel and Conversion Models

## 1. Funnel Architecture

The recruitment funnel represents sequential candidate transitions across the end-to-end recruitment lifecycle:

```
[ APPLIED ] ──► [ SCREENING ] ──► [ INTERVIEW ] ──► [ OFFER ] ──► [ HIRED ]
     │                │                  │               │
     ▼                ▼                  ▼               ▼
  Dropped          Dropped            Dropped         Declined /
(Rej/Withdrawn)  (Rej/Withdrawn)    (Rej/Withdrawn)   Expired
```

## 2. Stage Conversion Rates

Stage-to-stage conversions measure recruitment efficiency at each milestone:

1. **Application → Screening Conversion**:
   $$\text{Conv}_{\text{App}\to\text{Screen}} = \frac{\text{Screened Candidates}}{\text{Applications Received}} \times 100$$
2. **Screening → Interview Conversion**:
   $$\text{Conv}_{\text{Screen}\to\text{Int}} = \frac{\text{Interviewed Candidates}}{\text{Screened Candidates}} \times 100$$
3. **Interview → Offer Conversion**:
   $$\text{Conv}_{\text{Int}\to\text{Offer}} = \frac{\text{Candidates Extended Offers}}{\text{Interviewed Candidates}} \times 100$$
4. **Offer → Hire Conversion**:
   $$\text{Conv}_{\text{Offer}\to\text{Hire}} = \frac{\text{Confirmed Hires}}{\text{Offers Extended}} \times 100$$

## 3. Discrepancy Prevention

1. **Historical Snapshot vs. Live In-Flight**:
   Live in-flight counts indicate work-in-progress inventory, while historical entry counts represent throughput over time. Both views are surfaced cleanly in `RecruitmentFunnelAnalyticsDto`.
2. **Re-entries and Lateral Transitions**:
   Candidate status rollbacks or repeated interviews do not inflate stage entry counts; deduplication is enforced using candidate and application identifiers.

