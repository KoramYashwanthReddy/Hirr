# HirrApp Module 49 — Fair Hiring Mode: Blind Screening & Structured Bias Guardrails

## 1. Executive Summary

Module 49 delivers a production-grade **Fair Hiring Mode** for the HirrApp recruitment and applicant-tracking platform. The module establishes controlled candidate-identifying information masking, consistent job-related screening criteria, structured evaluations, and auditable recruiter unmasking decisions.

Crucially, **HirrApp does not use AI**. Fair Hiring Mode introduces zero AI-based screening, automated ranking, or algorithmic bias detection. Instead, it enforces explicit, deterministic process guardrails designed to minimize unconscious human bias during early screening stages and ensure accountable, evidence-based recruitment decisions.

---

## 2. Scope & Boundaries

### 2.1 In Scope
1. **Configurable Blind Screening Policies:** Job-level and company-level configuration defining masked recruitment stages, masked attributes, unmasked reviewer roles, and reveal preconditions.
2. **Backend-Enforced Information Masking:** Field-level masking in backend DTO projections (`applicantName`, `applicantEmail`, `location`, `avatarInitials`, `resumeDownloadUrl`, `formAnswers`) so sensitive identifying attributes are omitted before responses leave the service layer.
3. **Document Access Restrictions:** Protection against identity leakage via raw unredacted resume downloads (`.pdf`, `.docx`) during blind screening stages.
4. **Structured Screening & Evaluation Guardrails:** Integration with Module 17 (`JobScreeningCriteria`) and Module 23 (`CandidateEvaluation`, `Scorecard`) requiring documented evaluations prior to identity reveal.
5. **Controlled, Audited Reveal Workflow:** Authorized identity unmasking restricted to approved stages (e.g. `INTERVIEW`, `OFFER`, `HIRED`) with mandatory justification reasoning and immutable audit logging.
6. **Recruiter & Job Management UI:** Vanilla JavaScript interfaces for blind screening review, identity reveal modals, and job-level bias guardrail configuration.
7. **Database Migration:** Idempotent, non-destructive migration script `V113_1__fair_hiring_blind_screening_and_bias_guardrails.sql`.

### 2.2 Explicit Non-Goals
* **No AI Features:** HirrApp does not use machine learning or algorithmic candidate scoring/ranking.
* **No Legal Compliance Guarantees:** Process controls reduce unconscious bias exposure but do not certify automated compliance with employment law.
* **No Separate Applicant Tracking System:** All capabilities extend canonical `JobApplication`, `JobPosting`, and existing evaluation entities.

---

## 3. Technology Stack & Architecture

* **Language & Runtime:** Java 21, Spring Boot 3.x
* **Security & Multi-Tenancy:** Spring Security, JWT, `ApplicationRecruiterAuthorization`
* **Data Access & Persistence:** Spring Data JPA, Hibernate, PostgreSQL (Flyway migration `V113_1`)
* **Frontend:** HTML5, CSS3, Vanilla JavaScript (ES Modules, Fetch API)
* **Testing:** JUnit 5, Mockito, AssertJ

---

## 4. Final Module Status

* **Status:** **PASS** (100% verified via automated test suite, zero regressions, zero AI, non-destructive database preservation).
