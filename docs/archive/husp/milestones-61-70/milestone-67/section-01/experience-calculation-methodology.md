# Module 67: Experience Calculation Methodology and Overlapping Deduplication

## 1. Problem Statement & Double-Counting Vulnerability

In recruitment systems, candidates frequently hold concurrent roles (e.g. primary full-time employment alongside part-time consulting, advisory roles, or startup founding). Naively summing the duration of all employment records causes **double-counting inflation**, falsely portraying a candidate with 2 concurrent 1-year roles as possessing 2 years of experience within a 12-month calendar span.

---

## 2. Monthly Interval Union Algorithm

The `EmploymentIntervalMerger` component implements an interval union algorithm:

1. **Date Normalization**:
   - Start Month & Year converted to monthly absolute index:
     $$\text{startIndex} = (\text{startYear} \times 12) + \text{startMonth}$$
   - End Month & Year converted to monthly absolute index:
     $$\text{endIndex} = \begin{cases}
     (\text{currentYear} \times 12) + \text{currentMonth}, & \text{if } \text{currentlyWorking} = \text{true or } \text{endYear is null} \\
     (\text{endYear} \times 12) + \text{endMonth}, & \text{otherwise}
     \end{cases}$$
2. **Interval Validation & Bounding**:
   - Negative durations ($\text{endIndex} < \text{startIndex}$) and future start dates are safely skipped.
   - Forward dates exceeding the reference month are capped at the current reference index.
3. **Interval Sorting & Contiguous Merging**:
   - Intervals are sorted ascending by `startIndex`.
   - Adjacent or overlapping intervals are merged:
     $$\text{if } I_{k+1}.\text{start} \le I_k.\text{end} \implies I_k.\text{end} = \max(I_k.\text{end}, I_{k+1}.\text{end})$$
4. **Duration Summation**:
   $$\text{Total Deduplicated Months} = \sum_{I \in \text{Merged}} (I.\text{end} - I.\text{start} + 1)$$
   $$\text{Total Experience Years} = \text{round}\left(\frac{\text{Total Deduplicated Months}}{12.0}, 1\right)$$

---

## 3. Relevant vs Total Experience Calculation

Total experience reflects all professional work. **Relevant experience** is calculated strictly over intervals where candidate role metadata matches the requisition's domain:

- **Matching Signals**: Employment title, recorded skills used, and job descriptions are matched against domain keywords (e.g. "Java", "Backend Development").
- **Deduplicated Relevance**: Matching intervals undergo independent interval merging to calculate non-overlapping relevant months.
- **Insufficient Evidence Protection**: When a candidate profile provides only scalar experience years without underlying employment history intervals, relevant experience is explicitly reported as `INSUFFICIENT_INFORMATION` rather than guessing or assuming all experience was relevant.

