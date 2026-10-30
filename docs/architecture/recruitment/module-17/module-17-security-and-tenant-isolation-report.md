# Module 17 — Security & Tenant Isolation Report

## 1. Multi-Tenant Isolation Architecture

In HirrApp, recruitment operations enforce tenant isolation at both the service layer and the database layer.

### 1.1 Tenant Verification Rules
1. **Screening Criteria Access**:
   A recruiter may only configure, retrieve, or update screening criteria for jobs whose `companyId` matches the recruiter's active membership company (`authenticatedUser.getCompanyId()`).
   Any attempt to access or modify another company's criteria raises an `UnauthorizedException` (HTTP 403).
2. **Application Evaluation & Assessment Access**:
   A recruiter may only evaluate, review, or retrieve assessments for candidate applications whose `companyId` matches the recruiter's company. Cross-company evaluation throws `UnauthorizedException`.
3. **Candidate Privacy & Assessment Secrecy**:
   Candidates can never access internal scoring formulas, passing thresholds, reviewer summary notes, or second review comments.

---

## 2. Threat Modeling & Mitigation Matrix

| Threat ID | Threat Description | Attack Vector | Module 17 Mitigation | Verification Test |
|:---|:---|:---|:---|:---|
| **THR-17-01** | Cross-Tenant Criteria Tampering | Malicious company administrator attempts to alter criteria for a competitor's job. | `companyAccessPolicyService.enforceRecruitmentAccess(companyId, username, "UPDATE_JOB")` combined with `!companyId.equals(job.getCompanyId())` check. | Tested in `testCrossCompanyCriteriaConfigurationDenied` |
| **THR-17-02** | Cross-Tenant Assessment Espionage | Recruiter attempts to view qualification scores or candidate assessments from another company. | Validated in `getAssessmentByApplication` and `evaluateApplication` via `!companyId.equals(application.getCompanyId())`. | Tested in `testCrossCompanyApplicationEvaluationDenied` |
| **THR-17-03** | Arbitrary Expression / Code Injection | Attacker supplies SpEL, SQL, or JavaScript in criterion fields. | Strictly zero dynamic expression evaluation. Rules are evaluated through static, compiled Java switch statements. | Architecture review & test suite |
| **THR-17-04** | Lifecycle State Manipulation | Recruiter attempts to advance candidate directly without going through Module 14. | State progression delegates strictly to `ApplicationLifecycleEngine.executeTransition(cmd)` with optimistic locking and invariant matrix checks. | Tested in `testShortlistDelegatesToLifecycleEngine` |
| **THR-17-05** | Unauthorized Manual Override | Unauthorized actor attempts to alter screening recommendation or score. | Review submission requires authenticated company recruiter role and records durable audit log in `SuperAdminAuditLog`. | Tested in `AssessmentSubmissionTests` |

---

## 3. Fair-Hiring & Non-Discrimination Guardrails

1. **Purely Objective Criteria**: The rules engine strictly evaluates objective qualifications (experience years, verified skills, degrees, professional certifications, legal work authorization, screening question answers).
2. **Prohibited Characteristics**: The engine does not evaluate, store, or reference protected characteristics (age, gender, ethnicity, race, religion, sexual orientation, disability).
3. **No AI/LLM Hallucinations**: No machine learning models or black-box classifiers are permitted in qualification evaluations.

