package com.hyrrapp.modules.jobs.security;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.entity.CompanyRole;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.superadmin.entity.AuditSeverity;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.Optional;

@Slf4j
@Service
public class JobAuthorizationServiceImpl implements JobAuthorizationService {

    private final CompanyMemberRepository companyMemberRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final UserRepository userRepository;
    private final org.springframework.beans.factory.ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService> posterEligibilityServiceProvider;

    public JobAuthorizationServiceImpl(
            CompanyMemberRepository companyMemberRepository,
            CompanyAccessPolicyService companyAccessPolicyService,
            UserRepository userRepository,
            org.springframework.beans.factory.ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider
    ) {
        this(companyMemberRepository, companyAccessPolicyService, userRepository, auditLogServiceProvider, null);
    }

    @org.springframework.beans.factory.annotation.Autowired
    public JobAuthorizationServiceImpl(
            CompanyMemberRepository companyMemberRepository,
            CompanyAccessPolicyService companyAccessPolicyService,
            UserRepository userRepository,
            org.springframework.beans.factory.ObjectProvider<SuperAdminAuditLogService> auditLogServiceProvider,
            org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.jobs.service.IndividualPosterEligibilityService> posterEligibilityServiceProvider
    ) {
        this.companyMemberRepository = companyMemberRepository;
        this.companyAccessPolicyService = companyAccessPolicyService;
        this.userRepository = userRepository;
        this.auditLogServiceProvider = auditLogServiceProvider;
        this.posterEligibilityServiceProvider = posterEligibilityServiceProvider;
    }

    private boolean isAdminOrSuperAdmin(UserPrincipal principal) {
        if (principal == null) return false;
        if (principal.getRole() == Role.ADMIN || principal.getRole() == Role.SUPER_ADMIN) {
            return true;
        }
        if (principal.getAuthorities() != null) {
            return principal.getAuthorities().stream()
                    .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()) || "ROLE_SUPER_ADMIN".equals(a.getAuthority()));
        }
        return false;
    }

    private boolean isAdminOrSuperAdmin(String username, Long userId) {
        if (userId != null) {
            Optional<User> userOpt = userRepository.findById(userId);
            if (userOpt.isPresent()) {
                Role r = userOpt.get().getRole();
                return r == Role.ADMIN || r == Role.SUPER_ADMIN;
            }
        }
        if (username != null) {
            Optional<User> userOpt = userRepository.findByEmail(username.trim().toLowerCase());
            if (userOpt.isPresent()) {
                Role r = userOpt.get().getRole();
                return r == Role.ADMIN || r == Role.SUPER_ADMIN;
            }
        }
        return false;
    }

    private Optional<CompanyMember> getActiveCompanyMember(Long companyId, Long userId, String username) {
        if (companyId == null) return Optional.empty();
        Long uid = userId;
        if (uid == null && username != null) {
            uid = userRepository.findByEmail(username.trim().toLowerCase())
                    .map(User::getId)
                    .orElse(null);
        }
        if (uid == null) return Optional.empty();

        return companyMemberRepository.findByCompanyIdAndUserId(companyId, uid)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE);
    }

    private void auditSecurityDenial(Long actorId, String actorEmail, Long targetJobId, Long targetCompanyId, String action, String reason) {
        SuperAdminAuditLogService auditLogService = auditLogServiceProvider.getIfAvailable();
        if (auditLogService != null) {
            try {
                auditLogService.logAction(
                        actorId, actorEmail, targetJobId, null,
                        "SECURITY_DENIAL", reason + " [Action=" + action + "]",
                        "SECURITY", AuditSeverity.HIGH, "DENIED", targetCompanyId,
                        "{\"jobId\":" + targetJobId + ",\"action\":\"" + action + "\"}"
                );
            } catch (Exception ex) {
                log.warn("Failed to persist security denial audit log: {}", ex.getMessage());
            }
        }
    }

    @Override
    public boolean canViewJob(JobPosting job, UserPrincipal principal) {
        if (job == null) return false;

        // 1. Public active job within listing duration is viewable by anyone
        if (job.isPubliclyDiscoverable()) {
            return true;
        }

        // 1b. Module 31: Published jobs that were approved and are now closed or expired remain
        // viewable in read-only mode so candidates can see an honest "Applications Closed" state.
        // Draft, pending approval, rejected, or unapproved postings remain strictly private.
        boolean isApproved = (job.getApprovalStatus() == null || "APPROVED".equalsIgnoreCase(job.getApprovalStatus()));
        boolean isUnpublishedStatus = "DRAFT".equalsIgnoreCase(job.getStatus())
                || "PENDING_APPROVAL".equalsIgnoreCase(job.getStatus())
                || "REJECTED".equalsIgnoreCase(job.getStatus())
                || "ARCHIVED".equalsIgnoreCase(job.getStatus());

        if (isApproved && !isUnpublishedStatus && (job.getPublishedAt() != null || "CLOSED".equalsIgnoreCase(job.getStatus()) || "EXPIRED".equalsIgnoreCase(job.getStatus()) || (job.getExpiresAt() != null && job.getExpiresAt().isBefore(java.time.LocalDateTime.now())))) {
            return true;
        }

        // 2. Private/draft/pending/rejected jobs require authentication and explicit ownership or admin rights
        if (principal == null) {
            return false;
        }

        // 3. Platform administrators
        if (isAdminOrSuperAdmin(principal)) {
            return true;
        }

        // 4. Company-owned job
        if (job.getCompanyId() != null) {
            return getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername()).isPresent();
        }

        // 5. Individual poster job
        if (job.getUserId() != null) {
            return job.getUserId().equals(principal.getId());
        }

        return false;
    }

    @Override
    public void checkCanViewJob(JobPosting job, UserPrincipal principal) {
        if (job == null) {
            throw new ResourceNotFoundException("Job posting not found");
        }
        if (!canViewJob(job, principal)) {
            Long actorId = principal != null ? principal.getId() : null;
            String actorEmail = principal != null ? principal.getUsername() : "anonymous";
            auditSecurityDenial(actorId, actorEmail, job.getId(), job.getCompanyId(), "VIEW_JOB", "Unauthorized attempt to access private job");
            // If the job is non-public and actor does not belong to the tenant, return 404 to conceal resource existence
            throw new ResourceNotFoundException("Job posting not found with id: " + job.getId());
        }
    }

    @Override
    public void checkCanCreateJob(Long targetCompanyId, UserPrincipal principal) {
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required to create a job posting");
        }
        if (isAdminOrSuperAdmin(principal)) {
            return;
        }

        if (targetCompanyId != null) {
            enforceCompanyAccess(targetCompanyId, principal, "CREATE_JOB");
            CompanyMember member = getActiveCompanyMember(targetCompanyId, principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + targetCompanyId));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), null, targetCompanyId, "CREATE_JOB", "Interviewer attempted to create job");
                throw new UnauthorizedException("Access denied: interviewers cannot create job postings");
            }
        } else if (principal.getId() != null) {
            var eligibilityService = posterEligibilityServiceProvider.getIfAvailable();
            if (eligibilityService != null) {
                eligibilityService.enforcePostingEligibility(principal.getId(), "CREATE_DRAFT");
            }
        }
    }

    @Override
    public void checkCanEditJob(JobPosting job, UserPrincipal principal) {
        if (job == null) {
            throw new ResourceNotFoundException("Job posting not found");
        }
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required to edit a job posting");
        }
        if (isAdminOrSuperAdmin(principal)) {
            return;
        }

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "UPDATE_JOB");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "EDIT_JOB", "Interviewer attempted to edit job");
                throw new UnauthorizedException("Access denied: interviewers cannot edit job postings");
            }
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), null, "EDIT_JOB", "Cross-user job edit attempt");
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
        }
    }

    @Override
    public void checkCanSubmitForApproval(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "SUBMIT_APPROVAL");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "SUBMIT_APPROVAL", "Interviewer attempted to submit job for approval");
                throw new UnauthorizedException("Access denied: interviewers cannot submit jobs for approval");
            }
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
        }
    }

    @Override
    public void checkCanApproveOrRejectJob(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "APPROVE_JOB");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "APPROVE_REJECT_JOB", "Non-admin member attempted to approve/reject job");
                throw new UnauthorizedException("Only Company Owner or Company Admin can approve or reject job requisitions");
            }
        } else {
            throw new UnauthorizedException("Requisition approvals are only applicable to company job requisitions");
        }
    }

    @Override
    public void checkCanPublishOrScheduleJob(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "PUBLISH_JOB");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "PUBLISH_JOB", "Interviewer attempted to publish job");
                throw new UnauthorizedException("Access denied: interviewers cannot publish or schedule job postings");
            }
            if (member.getRole() == CompanyRole.HIRING_MANAGER && "PENDING_APPROVAL".equalsIgnoreCase(job.getStatus())) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "PUBLISH_JOB", "Hiring Manager attempted to publish pending approval job directly");
                throw new UnauthorizedException("Hiring Managers cannot publish jobs directly; submit for approval instead");
            }
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
            var eligibilityService = posterEligibilityServiceProvider.getIfAvailable();
            if (eligibilityService != null) {
                eligibilityService.enforcePostingEligibility(principal.getId(), "PUBLISH_JOB");
            }
        }
    }

    @Override
    public void checkCanManageLifecycle(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "MANAGE_LIFECYCLE");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "MANAGE_LIFECYCLE", "Interviewer attempted lifecycle transition");
                throw new UnauthorizedException("Access denied: interviewers cannot pause, resume, close, or reopen job postings");
            }
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
        }
    }

    @Override
    public void checkCanDeleteJob(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "DELETE_JOB");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() != CompanyRole.COMPANY_OWNER && member.getRole() != CompanyRole.COMPANY_ADMIN) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "DELETE_JOB", "Unauthorized deletion attempt");
                throw new UnauthorizedException("Only Company Owner or Company Admin can delete or archive company job postings");
            }
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
        }
    }

    @Override
    public void enforceCompanyAccess(Long companyId, UserPrincipal principal, String capability) {
        if (companyId == null) {
            throw new BadRequestException("A valid companyId is required");
        }
        if (principal == null) {
            throw new UnauthorizedException("Authentication is required");
        }
        if (isAdminOrSuperAdmin(principal)) {
            return;
        }

        CompanyMember member = getActiveCompanyMember(companyId, principal.getId(), principal.getUsername())
                .orElseThrow(() -> {
                    auditSecurityDenial(principal.getId(), principal.getUsername(), null, companyId, capability, "Cross-tenant access attempt to company " + companyId);
                    return new UnauthorizedException("Access denied: you do not have active membership in company " + companyId);
                });

        companyAccessPolicyService.enforceRecruitmentAccess(companyId, principal.getUsername(), capability);
    }

    @Override
    public void checkCanViewApplications(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "VIEW_APPLICATIONS");
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
        }
    }

    @Override
    public void checkCanViewAnalytics(Long targetCompanyId, Long targetUserId, UserPrincipal principal) {
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (targetCompanyId != null) {
            enforceCompanyAccess(targetCompanyId, principal, "VIEW_ANALYTICS");
            CompanyMember member = getActiveCompanyMember(targetCompanyId, principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + targetCompanyId));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                throw new UnauthorizedException("Access denied: interviewers cannot view company job analytics");
            }
        } else if (targetUserId != null) {
            if (!targetUserId.equals(principal.getId())) {
                throw new UnauthorizedException("Access denied: you cannot view analytics for another user");
            }
        }
    }

    @Override
    public void checkCanPromoteJob(JobPosting job, UserPrincipal principal) {
        if (job == null) throw new ResourceNotFoundException("Job posting not found");
        if (principal == null) throw new UnauthorizedException("Authentication is required");
        if (isAdminOrSuperAdmin(principal)) return;

        if (job.getCompanyId() != null) {
            enforceCompanyAccess(job.getCompanyId(), principal, "PROMOTE_JOB");
            CompanyMember member = getActiveCompanyMember(job.getCompanyId(), principal.getId(), principal.getUsername())
                    .orElseThrow(() -> new UnauthorizedException("Access denied: you do not have active membership in company " + job.getCompanyId()));

            if (member.getRole() == CompanyRole.INTERVIEWER) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), job.getCompanyId(), "PROMOTE_JOB", "Interviewer attempted to promote job");
                throw new UnauthorizedException("Access denied: interviewers cannot activate or manage job promotions");
            }
        } else if (job.getUserId() != null) {
            if (!job.getUserId().equals(principal.getId())) {
                auditSecurityDenial(principal.getId(), principal.getUsername(), job.getId(), null, "PROMOTE_JOB", "User attempted to promote another user's job");
                throw new UnauthorizedException("Access denied: you do not own job posting " + job.getId());
            }
        }
    }
}
