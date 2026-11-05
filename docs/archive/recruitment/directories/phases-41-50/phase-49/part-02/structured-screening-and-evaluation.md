# HirrApp Module 49 — Structured Screening & Evaluation

## 1. Principles of Job-Relevant Evaluation

Fair Hiring Mode requires recruitment decisions to be grounded in observable, job-related criteria rather than subjective impressions. HirrApp integrates with existing screening questions (Module 17) and structured scorecards (Module 23):

1. **Job-Related Screening Criteria:**
   * Requisitions define objective qualification questions (e.g. required certifications, years of hands-on experience, core technology proficiency).
   * Questions must relate directly to essential duties of the open requisition.
2. **Consistent Scorecards:**
   * Evaluators score candidates on structured 1–5 star scales with documented competencies (Technical Knowledge, System Design, Communication, Problem Solving).
   * Free-text evidence and rationale are mandatory for below-bar (1–2) or above-bar (4–5) recommendations.
3. **Decoupled Identity:**
   * Evaluators submit scorecards against the application ID and masked identifier (`Candidate #101`) without exposure to candidate demographic data.
4. **Precondition Enforcement:**
   * When `evaluationRequiredBeforeReveal` is active, recruiters cannot reveal candidate identity to prepare for on-site interviews or offers until at least one structured scorecard evaluation has been completed and persisted in `candidate_evaluations`.

---

## 2. Absence of AI and Algorithmic Bias

* **HirrApp does not use AI.**
* No candidate resumes are parsed or scored by Large Language Models or neural networks.
* No automated candidate ranking or automated rejection algorithms exist.
* All screening decisions and evaluation ratings are entered directly by authorized human recruiters and hiring managers.
