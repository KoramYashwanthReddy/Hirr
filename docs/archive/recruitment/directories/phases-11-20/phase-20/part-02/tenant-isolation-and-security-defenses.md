# Module 20 — Tenant Isolation & Security Defenses

## 1. Security Architecture & Threat Model

Module 20 operates in an enterprise multi-tenant environment where sensitive recruitment data—including candidate evaluation structures, interview schedules, panel assignments, and feedback templates—must be strictly protected from cross-tenant access, unauthorized modifications, and privilege escalation.

### 1.1 Threat Vectors Mitigated
1. **Insecure Direct Object Reference (IDOR)**:
   - Malicious actors attempting to access or manipulate another company's `InterviewPlan`, `InterviewPlanRound`, or `InterviewAssignment` by guessing database sequence IDs.
   - *Mitigation*: Every repository query enforces strict dual-key scoping: `findByIdAndCompanyId(id, companyId)`.
2. **Cross-Tenant Interviewer Impersonation**:
   - Assigning users belonging to Company B onto Company A's candidate evaluation panel.
   - *Mitigation*: Strict membership verification via `CompanyMemberRepository.findByUserIdAndCompanyId(...)` requiring `ACTIVE` status.
3. **Cross-Tenant Candidate Application Hijacking**:
   - Attempting to schedule an interview for another tenant's job application.
   - *Mitigation*: Verification that `application.companyId == companyId` prior to planning any interview instance.
4. **Lifecycle Bypass & State Manipulation**:
   - Attempting to interview rejected or un-screened applicants.
   - *Mitigation*: Integration with `ApplicationLifecycleEngine` enforcing valid source states (`SCREENING`, `SHORTLISTED`, `INTERVIEW`).

---

## 2. Authentication & Tenant Resolution Architecture

### 2.1 Resolution Hierarchy
In `InterviewPlanningController`, tenant identity is resolved via:
```java
private Long resolveUserCompanyId(UserPrincipal userPrincipal, Long explicitCompanyId) {
    if (userPrincipal == null) {
        throw new UnauthorizedException("Authentication is required");
    }
    User user = userRepository.findByEmail(userPrincipal.getUsername())
            .orElseThrow(() -> new UnauthorizedException("Authenticated user no longer exists"));

    if (user.getRole() == Role.ADMIN || user.getRole() == Role.SUPER_ADMIN) {
        if (explicitCompanyId != null) return explicitCompanyId;
        return companyRepository.findAll().stream().map(Company::getId).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("No company found"));
    }

    List<CompanyMember> memberships = companyMemberRepository.findByUserId(user.getId()).stream()
            .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
            .toList();

    if (memberships.isEmpty()) {
        throw new UnauthorizedException("Access denied: no active company membership found");
    }
    if (explicitCompanyId != null) {
        boolean belongs = memberships.stream()
                .anyMatch(m -> m.getCompany().getId().equals(explicitCompanyId));
        if (!belongs) {
            throw new UnauthorizedException("Access denied: user does not belong to specified company");
        }
        return explicitCompanyId;
    }
    return memberships.get(0).getCompany().getId();
}
```

---

## 3. Defense-in-Depth Database Integrity
1. **Foreign Key Cascade Protection**:
   - `interview_plans` links to `companies(id) ON DELETE CASCADE` and `job_postings(id) ON DELETE SET NULL`.
   - `interview_plan_rounds` links to `interview_plans(id) ON DELETE CASCADE`.
   - `interview_assignments` links to `interviews(id) ON DELETE CASCADE`, `companies(id) ON DELETE CASCADE`, and `users(id) ON DELETE CASCADE`.
2. **Unique Constraints**:
   - `uq_interview_assignment` on `(interview_id, interviewer_id)` ensures duplicate assignments are rejected at the database level even under concurrent requests.

