# Architecture and Domain Design — Module 53

## 1. Domain Modeling & Canonical Aggregation Principles
Module 53 operates strictly on authoritative, verified recruitment records. Rather than maintaining a brittle, duplicate shadow database for statistics, HirrApp derives analytics directly from canonical transaction tables:

1. **`job_applications`**: The primary entity tracking candidate job submissions, current lifecycle status (`APPLIED`, `SCREENING`, `INTERVIEW`, `OFFER`, `HIRED`, `REJECTED`, `WITHDRAWN`), timestamps, and role metadata.
2. **`application_status_history`**: Audit trail capturing every milestone transition, timestamp, actor, and progression rationale.
3. **`interviews`**: Formal scheduling records capturing interview rounds (`TECHNICAL`, `BEHAVIORAL`, `HR_ROUND`, `SYSTEM_DESIGN`), status (`SCHEDULED`, `COMPLETED`, `CANCELLED`), delivery format (`VIDEO`, `ONSITE`, `PHONE`), and durations.
4. **`job_offers`**: Authoritative compensation proposals capturing offer status (`DRAFT`, `EXTENDED`, `ACCEPTED`, `DECLINED`, `EXPIRED`), dates, and terms.
5. **`candidate_analytics_preferences`**: User-level settings persisting default time windows, monthly application goals, and monthly interview targets.

---

## 2. Statistical Formulas & Deterministic Engine

### A. Stage Progression & Monotonicity
The 5-stage recruitment funnel models progression through sequential milestones:
- Stage 1: **Applied** ($N_1 = \text{Total Applications in Scope}$)
- Stage 2: **Screening** ($N_2 = \text{Applications reaching Screening or beyond}$)
- Stage 3: **Interview** ($N_3 = \text{Applications with scheduled interviews or status} \ge \text{INTERVIEW}$)
- Stage 4: **Offer** ($N_4 = \text{Applications with generated job offers or status} \ge \text{OFFER}$)
- Stage 5: **Hired** ($N_5 = \text{Applications with status} = \text{HIRED} \lor \text{OfferStatus} = \text{ACCEPTED}$)

**Monotonicity Invariant**:
$$N_1 \ge N_2 \ge N_3 \ge N_4 \ge N_5$$

**Conversion Rate from Previous Stage**:
$$\text{Conversion Rate}_k = \begin{cases} 
100.0\% & k = 1 \\ 
\frac{N_k}{N_{k-1}} \times 100.0 & N_{k-1} > 0 \\ 
0.0\% & N_{k-1} = 0 
\end{cases}$$

### B. Response-Time Elapsed Duration
For any given application $A_i$ created at $T_0(A_i)$:
Let $T_{\text{first}}(A_i)$ be the earliest event timestamp where:
$$\text{Event} \in \{ \text{StatusHistory}(A_i, \text{newStatus} \ne \text{APPLIED}), \text{Interview}(A_i) \}$$
The elapsed response duration is:
$$D(A_i) = \frac{T_{\text{first}}(A_i) - T_0(A_i)}{86,400,000 \text{ ms}}$$
- **Arithmetic Mean**: $\bar{D} = \frac{1}{|S|} \sum_{A_i \in S} D(A_i)$
- **Median**: Middle value of ordered duration array $S$.
- **Buckets**: `< 3 days`, `3–7 days`, `8–14 days`, `15–30 days`, `> 30 days`.

### C. Period Comparison & Percentage Delta
Given metric value $M_{\text{cur}}$ and previous baseline $M_{\text{prev}}$:
$$\Delta = M_{\text{cur}} - M_{\text{prev}}$$
$$\Delta\% = \begin{cases} 
0.0\% & M_{\text{prev}} = 0 \land M_{\text{cur}} = 0 \\ 
+100.0\% & M_{\text{prev}} = 0 \land M_{\text{cur}} > 0 \\ 
-100.0\% & M_{\text{prev}} = 0 \land M_{\text{cur}} < 0 \\ 
\frac{M_{\text{cur}} - M_{\text{prev}}}{M_{\text{prev}}} \times 100.0 & M_{\text{prev}} \ne 0 
\end{cases}$$
Direction is assigned as `UP` if $\Delta > 0$, `DOWN` if $\Delta < 0$, and `FLAT` if $\Delta = 0$.

---

## 3. Zero-AI Principle
HirrApp's architecture strictly rejects synthetic AI scoring, generative resume assessments, and predictive machine learning models in candidate analytics. All calculations are grounded in transparent, reproducible, deterministic mathematics.

