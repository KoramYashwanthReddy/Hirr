package com.hyrrapp.interview.security;

import com.hyrrapp.interview.entity.Interview;
import com.hyrrapp.interview.entity.InterviewParticipant;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Objects;
import java.util.Set;

@Component
public class InterviewAccessGuard {

    private static final Set<String> COMPANY_MANAGERS = Set.of(
            "COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER", "HIRING_MANAGER", "ADMIN", "SUPER_ADMIN"
    );

    public void checkInterviewReadAccess(Interview interview, InterviewPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        String role = principal.getRole();
        if ("ADMIN".equals(role) || "SUPER_ADMIN".equals(role)) {
            return;
        }

        // Candidate can view their own interview
        if ("CANDIDATE".equals(role)) {
            if (!Objects.equals(principal.getUserId(), interview.getCandidateId())) {
                throw new AccessDeniedException("Access denied: You can only view your own interviews");
            }
            return;
        }

        // Company boundary check for enterprise users
        if (!Objects.equals(principal.getCompanyId(), interview.getCompanyId())) {
            throw new AccessDeniedException("Access denied: Cross-tenant interview access is strictly forbidden");
        }

        // If interviewer, check either company membership or participant assignment
        if ("INTERVIEWER".equals(role)) {
            boolean isAssigned = interview.getParticipants().stream()
                    .anyMatch(p -> Objects.equals(p.getUserId(), principal.getUserId()));
            if (!isAssigned && !Objects.equals(principal.getCompanyId(), interview.getCompanyId())) {
                throw new AccessDeniedException("Access denied: Interviewer is not assigned to this interview");
            }
        }
    }

    public void checkInterviewManageAccess(Interview interview, InterviewPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        String role = principal.getRole();
        if ("ADMIN".equals(role) || "SUPER_ADMIN".equals(role)) {
            return;
        }

        if (!COMPANY_MANAGERS.contains(role)) {
            throw new AccessDeniedException("Access denied: Insufficient permissions to manage interview lifecycle");
        }

        if (!Objects.equals(principal.getCompanyId(), interview.getCompanyId())) {
            throw new AccessDeniedException("Access denied: Cross-tenant interview modification is strictly forbidden");
        }
    }

    public void checkInterviewCreateAccess(Long targetCompanyId, InterviewPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        String role = principal.getRole();
        if ("ADMIN".equals(role) || "SUPER_ADMIN".equals(role)) {
            return;
        }

        if (!COMPANY_MANAGERS.contains(role)) {
            throw new AccessDeniedException("Access denied: Only recruiters and company admins can schedule interviews");
        }

        if (targetCompanyId != null && !Objects.equals(principal.getCompanyId(), targetCompanyId)) {
            throw new AccessDeniedException("Access denied: Cannot schedule interviews for another company");
        }
    }

    public void checkEvaluatorAccess(Interview interview, InterviewPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        String role = principal.getRole();
        if ("ADMIN".equals(role) || "SUPER_ADMIN".equals(role)) {
            return;
        }

        if ("CANDIDATE".equals(role)) {
            throw new AccessDeniedException("Access denied: Candidates cannot submit interview evaluations");
        }

        if (!Objects.equals(principal.getCompanyId(), interview.getCompanyId())) {
            throw new AccessDeniedException("Access denied: Cross-tenant evaluation submission is strictly forbidden");
        }

        boolean isAssigned = interview.getParticipants().stream()
                .anyMatch(p -> Objects.equals(p.getUserId(), principal.getUserId()));

        if (!isAssigned && !Set.of("COMPANY_OWNER", "COMPANY_ADMIN", "RECRUITER").contains(role)) {
            throw new AccessDeniedException("Access denied: Only assigned interviewers or recruiters can submit evaluations");
        }
    }

    public void checkEvaluationReadAccess(Interview interview, InterviewPrincipal principal) {
        if (principal == null) {
            throw new AccessDeniedException("Authentication required");
        }

        String role = principal.getRole();
        if ("CANDIDATE".equals(role)) {
            throw new AccessDeniedException("Access denied: Candidates are not permitted to view internal interview evaluations");
        }

        if ("ADMIN".equals(role) || "SUPER_ADMIN".equals(role)) {
            return;
        }

        if (!Objects.equals(principal.getCompanyId(), interview.getCompanyId())) {
            throw new AccessDeniedException("Access denied: Cross-tenant evaluation access is strictly forbidden");
        }
    }
}
