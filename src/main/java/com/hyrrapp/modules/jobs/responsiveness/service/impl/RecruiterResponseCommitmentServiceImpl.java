package com.hyrrapp.modules.jobs.responsiveness.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.service.CompanyAccessPolicyService;
import com.hyrrapp.modules.jobs.responsiveness.dto.CreateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.dto.RecruiterResponseCommitmentDto;
import com.hyrrapp.modules.jobs.responsiveness.dto.UpdateCommitmentRequest;
import com.hyrrapp.modules.jobs.responsiveness.entity.RecruiterResponseCommitment;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentLifecycleStatus;
import com.hyrrapp.modules.jobs.responsiveness.enums.CommitmentScope;
import com.hyrrapp.modules.jobs.responsiveness.repository.RecruiterResponseCommitmentRepository;
import com.hyrrapp.modules.jobs.responsiveness.service.RecruiterResponseCommitmentService;
import com.hyrrapp.modules.superadmin.entity.Company;
import com.hyrrapp.modules.superadmin.entity.JobPosting;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RecruiterResponseCommitmentServiceImpl implements RecruiterResponseCommitmentService {

    private final RecruiterResponseCommitmentRepository commitmentRepository;
    private final CompanyRepository companyRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final CompanyAccessPolicyService companyAccessPolicyService;
    private final org.springframework.beans.factory.ObjectProvider<com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService> auditLogServiceProvider;

    @Override
    @Transactional
    public RecruiterResponseCommitmentDto createCommitment(CreateCommitmentRequest request, String actorEmail) {
        if (request == null) {
            throw new BadRequestException("Commitment creation request cannot be null");
        }
        User actor = findUserByEmail(actorEmail);
        authorizeCompanyActor(request.getCompanyId(), actor, "MANAGE_COMMITMENTS");

        if (request.getExpectedDurationValue() == null || request.getExpectedDurationValue() <= 0) {
            throw new BadRequestException("Expected response duration must be positive");
        }
        if (request.getExpectedDurationUnit() == null) {
            throw new BadRequestException("Expected response duration unit is required");
        }
        if (request.getScope() == null) {
            throw new BadRequestException("Commitment scope is required");
        }

        JobPosting job = null;
        if (request.getScope() == CommitmentScope.JOB) {
            if (request.getJobId() == null) {
                throw new BadRequestException("Job ID is required for job-specific commitments");
            }
            job = jobPostingRepository.findById(request.getJobId())
                    .orElseThrow(() -> new ResourceNotFoundException("JobPosting", "id", request.getJobId()));
            if (!Objects.equals(job.getCompanyId(), request.getCompanyId())) {
                throw new BadRequestException("Job #" + request.getJobId() + " does not belong to company #" + request.getCompanyId());
            }
        } else if (request.getJobId() != null) {
            throw new BadRequestException("Job ID must be null for company-wide commitments");
        }

        LocalDateTime effectiveFrom = request.getEffectiveFrom() != null ? request.getEffectiveFrom() : LocalDateTime.now();
        LocalDateTime effectiveTo = request.getEffectiveTo();
        if (effectiveTo != null && !effectiveTo.isAfter(effectiveFrom)) {
            throw new BadRequestException("Effective end date must be after effective start date");
        }

        CommitmentLifecycleStatus initialStatus = Boolean.TRUE.equals(request.getActivateImmediately())
                ? CommitmentLifecycleStatus.ACTIVE
                : CommitmentLifecycleStatus.DRAFT;

        RecruiterResponseCommitment commitment = RecruiterResponseCommitment.builder()
                .companyId(request.getCompanyId())
                .jobId(job != null ? job.getId() : null)
                .scope(request.getScope())
                .expectedDurationValue(request.getExpectedDurationValue())
                .expectedDurationUnit(request.getExpectedDurationUnit())
                .candidateExplanation(request.getCandidateExplanation().trim())
                .status(initialStatus)
                .effectiveFrom(effectiveFrom)
                .effectiveTo(effectiveTo)
                .createdByUserId(actor.getId())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        RecruiterResponseCommitment saved = commitmentRepository.save(commitment);
        log.info("Created response commitment #{} (scope: {}, status: {}) for company #{} by {}",
                saved.getId(), saved.getScope(), saved.getStatus(), saved.getCompanyId(), actorEmail);

        if (auditLogServiceProvider != null && auditLogServiceProvider.getIfAvailable() != null) {
            try {
                auditLogServiceProvider.getIfAvailable().logAction(
                        actor.getId(),
                        actor.getEmail(),
                        saved.getId(),
                        null,
                        "RECRUITER_COMMITMENT_CREATED",
                        "Created response commitment #" + saved.getId() + " (scope: " + saved.getScope() + ") for company #" + saved.getCompanyId(),
                        "TENANT_GOVERNANCE",
                        com.hyrrapp.modules.superadmin.entity.AuditSeverity.LOW,
                        "SUCCESS",
                        saved.getCompanyId(),
                        "{\"commitmentId\":" + saved.getId() + ",\"scope\":\"" + saved.getScope() + "\",\"duration\":" + saved.getExpectedDurationValue() + "}"
                );
            } catch (Exception e) {
                log.warn("Failed to record audit log for commitment creation: {}", e.getMessage());
            }
        }

        return RecruiterResponseCommitmentDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public RecruiterResponseCommitmentDto updateCommitment(Long commitmentId, UpdateCommitmentRequest request, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        RecruiterResponseCommitment commitment = findCommitment(commitmentId);
        authorizeCompanyActor(commitment.getCompanyId(), actor, "MANAGE_COMMITMENTS");

        if (commitment.getStatus() == CommitmentLifecycleStatus.WITHDRAWN || commitment.getStatus() == CommitmentLifecycleStatus.EXPIRED) {
            throw new BadRequestException("Cannot update commitment in terminal state " + commitment.getStatus());
        }

        if (request.getExpectedDurationValue() != null) {
            if (request.getExpectedDurationValue() <= 0) {
                throw new BadRequestException("Expected response duration must be positive");
            }
            commitment.setExpectedDurationValue(request.getExpectedDurationValue());
        }

        if (request.getExpectedDurationUnit() != null) {
            commitment.setExpectedDurationUnit(request.getExpectedDurationUnit());
        }

        if (request.getCandidateExplanation() != null && !request.getCandidateExplanation().isBlank()) {
            commitment.setCandidateExplanation(request.getCandidateExplanation().trim());
        }

        if (request.getEffectiveFrom() != null) {
            commitment.setEffectiveFrom(request.getEffectiveFrom());
        }

        if (request.getEffectiveTo() != null) {
            if (!request.getEffectiveTo().isAfter(commitment.getEffectiveFrom())) {
                throw new BadRequestException("Effective end date must be after effective start date");
            }
            commitment.setEffectiveTo(request.getEffectiveTo());
        }

        commitment.setUpdatedAt(LocalDateTime.now());
        RecruiterResponseCommitment updated = commitmentRepository.save(commitment);
        log.info("Updated response commitment #{} for company #{} by {}", updated.getId(), updated.getCompanyId(), actorEmail);
        return RecruiterResponseCommitmentDto.fromEntity(updated);
    }

    @Override
    @Transactional
    public RecruiterResponseCommitmentDto activateCommitment(Long commitmentId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        RecruiterResponseCommitment commitment = findCommitment(commitmentId);
        authorizeCompanyActor(commitment.getCompanyId(), actor, "MANAGE_COMMITMENTS");

        if (!commitment.getStatus().canBeActivated()) {
            throw new BadRequestException("Only DRAFT commitments can be activated (current status: " + commitment.getStatus() + ")");
        }

        commitment.setStatus(CommitmentLifecycleStatus.ACTIVE);
        commitment.setEffectiveFrom(LocalDateTime.now());
        commitment.setUpdatedAt(LocalDateTime.now());

        RecruiterResponseCommitment activated = commitmentRepository.save(commitment);
        log.info("Activated response commitment #{} for company #{} by {}", activated.getId(), activated.getCompanyId(), actorEmail);
        return RecruiterResponseCommitmentDto.fromEntity(activated);
    }

    @Override
    @Transactional
    public RecruiterResponseCommitmentDto withdrawCommitment(Long commitmentId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        RecruiterResponseCommitment commitment = findCommitment(commitmentId);
        authorizeCompanyActor(commitment.getCompanyId(), actor, "MANAGE_COMMITMENTS");

        if (!commitment.getStatus().canBeWithdrawn()) {
            throw new BadRequestException("Commitment is already in state " + commitment.getStatus() + " and cannot be withdrawn");
        }

        commitment.setStatus(CommitmentLifecycleStatus.WITHDRAWN);
        commitment.setEffectiveTo(LocalDateTime.now());
        commitment.setUpdatedAt(LocalDateTime.now());

        RecruiterResponseCommitment withdrawn = commitmentRepository.save(commitment);
        log.info("Withdrew response commitment #{} for company #{} by {}", withdrawn.getId(), withdrawn.getCompanyId(), actorEmail);
        return RecruiterResponseCommitmentDto.fromEntity(withdrawn);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruiterResponseCommitmentDto> getCommitmentsForCompany(Long companyId, String actorEmail) {
        User actor = findUserByEmail(actorEmail);
        authorizeCompanyActor(companyId, actor, "VIEW_COMMITMENTS");

        return commitmentRepository.findByCompanyIdOrderByCreatedAtDesc(companyId).stream()
                .map(RecruiterResponseCommitmentDto::fromEntity)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RecruiterResponseCommitment> resolveEffectiveCommitmentEntity(Long jobId, Long companyId) {
        LocalDateTime now = LocalDateTime.now();
        // Precedence Rule: Job-specific commitment takes precedence over Company-wide commitment
        if (jobId != null) {
            Optional<RecruiterResponseCommitment> jobCommitment = commitmentRepository.findFirstActiveByJobId(jobId, now);
            if (jobCommitment.isPresent()) {
                return jobCommitment;
            }
        }
        if (companyId != null) {
            return commitmentRepository.findFirstActiveByCompanyId(companyId, now);
        }
        return Optional.empty();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RecruiterResponseCommitmentDto> getEffectiveCommitmentForJob(Long jobId) {
        if (jobId == null) return Optional.empty();
        JobPosting job = jobPostingRepository.findById(jobId).orElse(null);
        if (job == null) return Optional.empty();

        return resolveEffectiveCommitmentEntity(job.getId(), job.getCompanyId())
                .map(RecruiterResponseCommitmentDto::fromEntity);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RecruiterResponseCommitmentDto> getEffectiveCommitmentForCompany(Long companyId) {
        if (companyId == null) return Optional.empty();
        return commitmentRepository.findFirstActiveByCompanyId(companyId, LocalDateTime.now())
                .map(RecruiterResponseCommitmentDto::fromEntity);
    }

    private RecruiterResponseCommitment findCommitment(Long commitmentId) {
        return commitmentRepository.findById(commitmentId)
                .orElseThrow(() -> new ResourceNotFoundException("RecruiterResponseCommitment", "id", commitmentId));
    }

    private User findUserByEmail(String email) {
        if (email == null || email.isBlank()) {
            throw new UnauthorizedException("Authentication is required");
        }
        return userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + email));
    }

    private void authorizeCompanyActor(Long companyId, User actor, String capability) {
        if (actor.getRole() == Role.ADMIN || actor.getRole() == Role.SUPER_ADMIN) {
            return;
        }
        if (actor.getRole() == Role.USER) {
            throw new UnauthorizedException("Candidate accounts cannot manage employer response commitments");
        }
        try {
            companyAccessPolicyService.enforceRecruitmentAccess(companyId, actor.getEmail(), capability);
        } catch (Exception ex) {
            throw new UnauthorizedException("Access denied: actor is not authorized for company #" + companyId + " (" + ex.getMessage() + ")");
        }
    }
}

