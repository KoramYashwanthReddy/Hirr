# HUSP Module 82: Zero-Result and Search Experience Monitoring

## 1. Zero-Result and Low-Result Tracking

Integrating directly with Module 78 (Zero-Result Recovery), Module 82 tracks:
* **Zero-Result Rate**: Percentage of searches yielding exactly 0 results (Target: $\le 4.0\%$).
* **Low-Result Rate**: Percentage of searches yielding $\le 3$ results (Target: $\le 8.0\%$).
* **Recovery Acceptance Rate**: Frequency with which recruiters apply Module 78 recommendations (e.g. relaxing AND/OR, dropping restrictive location filters).
* **Distinction of Causes**:
  - Genuine Zero-Result (niche candidate combination not in database)
  - Pathological Query Syntax (invalid boolean syntax rejected by profiler)
  - Security / Authorization Scoping (tenant isolation or privacy exclusion)

## 2. Refinement and Search Session Behavioral Signals

Search quality also reflects recruiter friction during search sessions:
* **Query Refinement Rate**: Percentage of searches where the user reformulated keywords within 60 seconds (indicates initial query dissatisfaction).
* **Filter Modification Rate**: Frequency of adjusting faceted filters (experience, location, remoteType).
* **Search-to-Open Rate**: Percentage of search result pages that lead to at least one candidate profile view or job details inspection.
* **Dwell Time**: Duration spent evaluating an opened profile before returning to search results (longer dwell times indicate result usefulness).

