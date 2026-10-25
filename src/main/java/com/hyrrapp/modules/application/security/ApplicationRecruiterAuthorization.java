package com.hyrrapp.modules.application.security;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * Resolves application tenant ownership only from persisted company/job identifiers,
 * then applies the established company recruitment policy for the authenticated actor.
 */
@Component
@RequiredArgsConstructor
public class ApplicationRecruiterAuthorization {

    private final JobPostingRepository jobPostingRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;

    public Long authorizeApplication(JobApplication application, String userEmail, String capability) {
        Long companyId = resolveCompanyId(application);
        authorizeCompany(companyId, userEmail, capability);
        return companyId;
    }

    public void authorizeCompany(Long companyId, String userEmail, String capability) {
        if (companyId == null) {
            throw new AccessDeniedException("Application has no authoritative company ownership");
        }
        companyAccessPolicyService.enforceRecruitmentAccess(companyId, userEmail, capability);
    }

    public Long resolveJobCompanyId(Long jobId, Long requestedCompanyId) {
        if (jobId == null) {
            throw new AccessDeniedException("A job is required to establish application ownership");
        }
        JobPosting job = jobPostingRepository.findById(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", jobId));
        Long companyId = job.getCompanyId();
        if (companyId == null || (requestedCompanyId != null && !Objects.equals(companyId, requestedCompanyId))) {
            throw new AccessDeniedException("Job does not have the requested authoritative company ownership");
        }
        return companyId;
    }

    public Long resolveCompanyId(JobApplication application) {
        if (application == null) {
            throw new AccessDeniedException("Application ownership is unavailable");
        }

        Long applicationCompanyId = application.getCompanyId();
        Long jobId = application.getJobId();
        if (jobId == null) {
            if (applicationCompanyId == null) {
                throw new AccessDeniedException("Application has no authoritative company ownership");
            }
            return applicationCompanyId;
        }

        Long jobCompanyId = resolveJobCompanyId(jobId, null);
        if (applicationCompanyId != null && !Objects.equals(applicationCompanyId, jobCompanyId)) {
            throw new AccessDeniedException("Application and job company ownership do not match");
        }
        return jobCompanyId;
    }
}
