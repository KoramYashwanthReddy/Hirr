package com.hyrrapp.modules.interview.service.impl;

import com.hyrrapp.common.exception.ApplicationNotInInterviewStageException;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.DuplicateResourceException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.application.entity.ApplicationStatus;
import com.hyrrapp.modules.application.entity.JobApplication;
import com.hyrrapp.modules.application.lifecycle.ApplicationLifecycleEngine;
import com.hyrrapp.modules.application.lifecycle.ApplicationTransitionCommand;
import com.hyrrapp.modules.application.repository.JobApplicationRepository;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.entity.CompanyMember;
import com.hyrrapp.modules.company.entity.CompanyMemberStatus;
import com.hyrrapp.modules.company.repository.CompanyMemberRepository;
import com.hyrrapp.modules.interview.dto.*;
import com.hyrrapp.modules.interview.entity.*;
import com.hyrrapp.modules.interview.enums.*;
import com.hyrrapp.modules.interview.mapper.InterviewMapper;
import com.hyrrapp.modules.interview.repository.InterviewAssignmentRepository;
import com.hyrrapp.modules.interview.repository.InterviewPlanRepository;
import com.hyrrapp.modules.interview.repository.InterviewPlanRoundRepository;
import com.hyrrapp.modules.interview.repository.InterviewRepository;
import com.hyrrapp.modules.interview.service.InterviewPlanService;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewPlanServiceImpl implements InterviewPlanService {

    private final InterviewPlanRepository interviewPlanRepository;
    private final InterviewPlanRoundRepository interviewPlanRoundRepository;
    private final InterviewAssignmentRepository interviewAssignmentRepository;
    private final InterviewRepository interviewRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final JobPostingRepository jobPostingRepository;
    private final UserRepository userRepository;
    private final CompanyMemberRepository companyMemberRepository;
    private final ApplicationLifecycleEngine applicationLifecycleEngine;

    @Override
    @Transactional
    public InterviewPlanDto createPlan(Long companyId, CreateInterviewPlanRequest request, Long userId) {
        if (companyId == null) {
            throw new BadRequestException("Company ID is required");
        }
        if (request.getJobId() != null) {
            jobPostingRepository.findByIdAndCompanyId(request.getJobId(), companyId)
                    .orElseThrow(() -> new ResourceNotFoundException("Job posting not found for id: " + request.getJobId() + " within company"));
        }

        InterviewPlan plan = InterviewPlan.builder()
                .companyId(companyId)
                .jobId(request.getJobId())
                .name(request.getName().trim())
                .description(request.getDescription())
                .status(InterviewPlanStatus.DRAFT)
                .createdByUserId(userId)
                .build();

        InterviewPlan saved = interviewPlanRepository.save(plan);
        log.info("Created interview plan id={} for companyId={}, jobId={}", saved.getId(), companyId, request.getJobId());
        return toPlanDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public InterviewPlanDto getPlan(Long companyId, Long planId) {
        InterviewPlan plan = interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));
        return toPlanDto(plan);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewPlanDto> listPlans(Long companyId, Long jobId) {
        List<InterviewPlan> plans;
        if (jobId != null) {
            plans = interviewPlanRepository.findByCompanyIdAndJobId(companyId, jobId);
        } else {
            plans = interviewPlanRepository.findByCompanyId(companyId);
        }
        return plans.stream().map(this::toPlanDto).collect(Collectors.toList());
    }

    @Override
    @Transactional
    public InterviewPlanDto activatePlan(Long companyId, Long planId) {
        InterviewPlan plan = interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));

        if (plan.getRounds() == null || plan.getRounds().isEmpty()) {
            throw new BadRequestException("Cannot activate interview plan with zero rounds configured");
        }

        plan.setStatus(InterviewPlanStatus.ACTIVE);
        InterviewPlan updated = interviewPlanRepository.save(plan);
        log.info("Activated interview plan id={} for companyId={}", updated.getId(), companyId);
        return toPlanDto(updated);
    }

    @Override
    @Transactional
    public InterviewPlanDto archivePlan(Long companyId, Long planId) {
        InterviewPlan plan = interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));

        plan.setStatus(InterviewPlanStatus.ARCHIVED);
        InterviewPlan updated = interviewPlanRepository.save(plan);
        log.info("Archived interview plan id={} for companyId={}", updated.getId(), companyId);
        return toPlanDto(updated);
    }

    @Override
    @Transactional
    public InterviewPlanRoundDto addRound(Long companyId, Long planId, CreateRoundRequest request) {
        InterviewPlan plan = interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));

        if (plan.getStatus() == InterviewPlanStatus.ARCHIVED) {
            throw new BadRequestException("Cannot add rounds to an ARCHIVED interview plan");
        }

        int sequence = request.getSequenceOrder() != null ? request.getSequenceOrder() : (plan.getRounds().size() + 1);

        InterviewPlanRound round = InterviewPlanRound.builder()
                .plan(plan)
                .roundName(request.getRoundName().trim())
                .roundType(request.getRoundType())
                .sequenceOrder(sequence)
                .expectedDurationMinutes(request.getExpectedDurationMinutes() != null ? request.getExpectedDurationMinutes() : 60)
                .isRequired(request.getIsRequired() != null ? request.getIsRequired() : true)
                .objective(request.getObjective())
                .evaluationTemplateKey(request.getEvaluationTemplateKey())
                .build();

        InterviewPlanRound saved = interviewPlanRoundRepository.save(round);
        plan.getRounds().add(saved);
        log.info("Added round id={} ({}) sequence={} to plan id={}", saved.getId(), saved.getRoundName(), saved.getSequenceOrder(), planId);
        return toRoundDto(saved);
    }

    @Override
    @Transactional
    public InterviewPlanRoundDto updateRound(Long companyId, Long planId, Long roundId, CreateRoundRequest request) {
        interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));

        InterviewPlanRound round = interviewPlanRoundRepository.findByIdAndPlanId(roundId, planId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan round not found for id: " + roundId));

        round.setRoundName(request.getRoundName().trim());
        round.setRoundType(request.getRoundType());
        if (request.getSequenceOrder() != null) {
            round.setSequenceOrder(request.getSequenceOrder());
        }
        if (request.getExpectedDurationMinutes() != null) {
            round.setExpectedDurationMinutes(request.getExpectedDurationMinutes());
        }
        if (request.getIsRequired() != null) {
            round.setIsRequired(request.getIsRequired());
        }
        round.setObjective(request.getObjective());
        round.setEvaluationTemplateKey(request.getEvaluationTemplateKey());

        InterviewPlanRound updated = interviewPlanRoundRepository.save(round);
        return toRoundDto(updated);
    }

    @Override
    @Transactional
    public void deleteRound(Long companyId, Long planId, Long roundId) {
        InterviewPlan plan = interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));

        if (plan.getStatus() == InterviewPlanStatus.ARCHIVED) {
            throw new BadRequestException("Cannot delete rounds from an ARCHIVED interview plan");
        }

        InterviewPlanRound round = interviewPlanRoundRepository.findByIdAndPlanId(roundId, planId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan round not found for id: " + roundId));

        interviewPlanRoundRepository.delete(round);
        plan.getRounds().removeIf(r -> Objects.equals(r.getId(), roundId));

        // Renumber remaining rounds sequentially
        List<InterviewPlanRound> remaining = interviewPlanRoundRepository.findByPlanIdOrderBySequenceOrderAsc(planId);
        int seq = 1;
        for (InterviewPlanRound r : remaining) {
            r.setSequenceOrder(seq++);
            interviewPlanRoundRepository.save(r);
        }
        log.info("Deleted round id={} from plan id={} and re-sequenced remaining", roundId, planId);
    }

    @Override
    @Transactional
    public List<InterviewPlanRoundDto> reorderRounds(Long companyId, Long planId, ReorderRoundsRequest request) {
        interviewPlanRepository.findByIdAndCompanyId(planId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan not found for id: " + planId));

        List<InterviewPlanRound> existingRounds = interviewPlanRoundRepository.findByPlanIdOrderBySequenceOrderAsc(planId);
        Set<Long> existingIds = existingRounds.stream().map(InterviewPlanRound::getId).collect(Collectors.toSet());
        List<Long> requestedIds = request.getRoundIds();

        if (requestedIds == null || requestedIds.size() != existingRounds.size() || !existingIds.containsAll(requestedIds)) {
            throw new BadRequestException("Reorder list must contain exactly all current round IDs belonging to this plan");
        }

        Map<Long, InterviewPlanRound> roundMap = existingRounds.stream().collect(Collectors.toMap(InterviewPlanRound::getId, r -> r));
        List<InterviewPlanRoundDto> updatedDtos = new ArrayList<>();

        for (int i = 0; i < requestedIds.size(); i++) {
            Long rid = requestedIds.get(i);
            InterviewPlanRound round = roundMap.get(rid);
            round.setSequenceOrder(i + 1);
            InterviewPlanRound saved = interviewPlanRoundRepository.save(round);
            updatedDtos.add(toRoundDto(saved));
        }

        log.info("Reordered {} rounds for plan id={}", updatedDtos.size(), planId);
        return updatedDtos;
    }

    @Override
    @Transactional
    public InterviewResponse planInterviewForApplication(Long companyId, Long applicationId, PlanInterviewForApplicationRequest request, Long userId) {
        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Job application not found for id: " + applicationId));

        if (!Objects.equals(application.getCompanyId(), companyId)) {
            throw new ResourceNotFoundException("Job application not found within company scope");
        }

        ApplicationStatus currentStatus = application.getStatus();
        if (currentStatus == ApplicationStatus.HIRED || currentStatus == ApplicationStatus.REJECTED || currentStatus == ApplicationStatus.WITHDRAWN) {
            throw new ApplicationNotInInterviewStageException("Cannot plan interview: application is in terminal state " + currentStatus);
        }
        if (currentStatus == ApplicationStatus.APPLIED) {
            throw new ApplicationNotInInterviewStageException("Cannot plan interview: application must be screened or shortlisted first");
        }

        // If in SCREENING or SHORTLISTED, transition to INTERVIEW stage
        if (currentStatus == ApplicationStatus.SCREENING || currentStatus == ApplicationStatus.SHORTLISTED) {
            try {
                User actor = userId != null ? userRepository.findById(userId).orElse(null) : null;
                applicationLifecycleEngine.executeTransition(ApplicationTransitionCommand.builder()
                        .applicationId(applicationId)
                        .targetStatus(ApplicationStatus.INTERVIEW)
                        .reason("Automatic transition triggered by interview round planning")
                        .notes("Scheduled round id " + request.getPlanRoundId())
                        .actorEmail(actor != null ? actor.getEmail() : "system@hyrrapp.com")
                        .actorRole("RECRUITER")
                        .build());
            } catch (Exception e) {
                log.warn("Lifecycle transition exception during interview planning: {}", e.getMessage());
                // Fallback direct status update if lifecycle engine had custom check
                application.setStatus(ApplicationStatus.INTERVIEW);
                jobApplicationRepository.save(application);
            }
        }

        InterviewPlanRound round = interviewPlanRoundRepository.findById(request.getPlanRoundId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview plan round not found for id: " + request.getPlanRoundId()));

        InterviewPlan plan = round.getPlan();
        if (!Objects.equals(plan.getCompanyId(), companyId)) {
            throw new BadRequestException("Interview plan round belongs to a different company");
        }

        InterviewRound canonicalRound = mapToInterviewRound(round.getRoundType());
        int duration = request.getDurationMinutes() != null && request.getDurationMinutes() > 0
                ? request.getDurationMinutes()
                : round.getExpectedDurationMinutes();

        Interview interview = Interview.builder()
                .application(application)
                .companyId(companyId)
                .planId(plan.getId())
                .planRoundId(round.getId())
                .round(canonicalRound)
                .interviewType(request.getInterviewType() != null ? request.getInterviewType() : InterviewType.VIDEO)
                .status(InterviewStatus.SCHEDULED)
                .scheduledAt(request.getScheduledAt())
                .durationMinutes(duration)
                .stage(round.getRoundName())
                .interviewTitle(round.getRoundName())
                .location(request.getLocation())
                .meetingLink(request.getMeetingLink())
                .meetingPlatform(request.getMeetingPlatform())
                .description(round.getObjective())
                .notes(request.getNotes())
                .build();

        Interview saved = interviewRepository.save(interview);
        log.info("Planned interview id={} for application id={}, round id={}, scheduled at {}",
                saved.getId(), applicationId, round.getId(), saved.getScheduledAt());

        return InterviewMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public InterviewAssignmentDto assignInterviewer(Long companyId, Long interviewId, AssignInterviewerRequest request, Long assignedByUserId) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        if (!Objects.equals(interview.getCompanyId(), companyId)) {
            throw new ResourceNotFoundException("Interview not found within company scope");
        }

        User interviewer = userRepository.findById(request.getInterviewerId())
                .orElseThrow(() -> new ResourceNotFoundException("Interviewer user not found for id: " + request.getInterviewerId()));

        if (!interviewer.isActive() || interviewer.isDeleted()) {
            throw new BadRequestException("Interviewer account is inactive or deleted");
        }

        // Verify company membership
        boolean isCompanyMember = companyMemberRepository.findByUserIdAndCompanyId(interviewer.getId(), companyId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();

        if (!isCompanyMember) {
            throw new BadRequestException("Interviewer does not belong to the target company as an active member");
        }

        // Duplicate prevention
        if (interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(interviewId, interviewer.getId())) {
            throw new DuplicateResourceException("Interviewer is already assigned to this interview");
        }

        InterviewAssignment assignment = InterviewAssignment.builder()
                .interview(interview)
                .companyId(companyId)
                .interviewer(interviewer)
                .role(request.getRole() != null ? request.getRole() : InterviewerAssignmentRole.PANEL_MEMBER)
                .status(AssignmentStatus.ASSIGNED)
                .assignedByUserId(assignedByUserId)
                .notes(request.getNotes())
                .build();

        InterviewAssignment saved = interviewAssignmentRepository.save(assignment);

        // If interview has no primary interviewer or assigned role is LEAD, sync primary interviewer fields
        if (interview.getInterviewer() == null || assignment.getRole() == InterviewerAssignmentRole.LEAD) {
            interview.setInterviewer(interviewer);
            interview.setInterviewerName(interviewer.getName());
            interview.setInterviewerEmail(interviewer.getEmail());
            interviewRepository.save(interview);
        }

        log.info("Assigned interviewer id={} to interview id={} with role={}", interviewer.getId(), interviewId, saved.getRole());
        return toAssignmentDto(saved);
    }

    @Override
    @Transactional
    public InterviewAssignmentDto reassignInterviewer(Long companyId, Long interviewId, Long assignmentId, ReassignInterviewerRequest request, Long reassignedByUserId) {
        interviewRepository.findById(interviewId)
                .filter(i -> Objects.equals(i.getCompanyId(), companyId))
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        InterviewAssignment assignment = interviewAssignmentRepository.findByIdAndInterviewIdAndCompanyId(assignmentId, interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview assignment not found for id: " + assignmentId));

        if (Objects.equals(assignment.getInterviewerId(), request.getNewInterviewerId())) {
            throw new BadRequestException("Cannot reassign to the currently assigned interviewer");
        }

        User newInterviewer = userRepository.findById(request.getNewInterviewerId())
                .orElseThrow(() -> new ResourceNotFoundException("New interviewer user not found for id: " + request.getNewInterviewerId()));

        if (!newInterviewer.isActive() || newInterviewer.isDeleted()) {
            throw new BadRequestException("New interviewer account is inactive or deleted");
        }

        boolean isMember = companyMemberRepository.findByUserIdAndCompanyId(newInterviewer.getId(), companyId)
                .filter(m -> m.getStatus() == CompanyMemberStatus.ACTIVE)
                .isPresent();

        if (!isMember) {
            throw new BadRequestException("New interviewer does not belong to the target company as an active member");
        }

        if (interviewAssignmentRepository.existsByInterviewIdAndInterviewerId(interviewId, newInterviewer.getId())) {
            throw new DuplicateResourceException("New interviewer is already assigned to this interview");
        }

        Long oldInterviewerId = assignment.getInterviewerId();
        assignment.setInterviewer(newInterviewer);
        assignment.setStatus(AssignmentStatus.ASSIGNED);
        assignment.setReassignmentReason(request.getReason());
        if (request.getNotes() != null) {
            assignment.setNotes(request.getNotes());
        }

        InterviewAssignment updated = interviewAssignmentRepository.save(assignment);
        log.info("Reassigned assignment id={} on interview id={} from interviewer id={} to id={} reason='{}'",
                assignmentId, interviewId, oldInterviewerId, newInterviewer.getId(), request.getReason());

        return toAssignmentDto(updated);
    }

    @Override
    @Transactional
    public void removeAssignment(Long companyId, Long interviewId, Long assignmentId, String reason, Long removedByUserId) {
        InterviewAssignment assignment = interviewAssignmentRepository.findByIdAndInterviewIdAndCompanyId(assignmentId, interviewId, companyId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview assignment not found for id: " + assignmentId));

        interviewAssignmentRepository.delete(assignment);
        log.info("Removed assignment id={} from interview id={} by user id={}, reason='{}'",
                assignmentId, interviewId, removedByUserId, reason);
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewAssignmentDto> getInterviewAssignments(Long companyId, Long interviewId) {
        interviewRepository.findById(interviewId)
                .filter(i -> Objects.equals(i.getCompanyId(), companyId))
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found for id: " + interviewId));

        return interviewAssignmentRepository.findByInterviewIdAndCompanyId(interviewId, companyId).stream()
                .map(this::toAssignmentDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<InterviewerCandidateDto> getEligibleInterviewers(Long companyId) {
        List<CompanyMember> activeMembers = companyMemberRepository.findByCompanyIdAndStatus(companyId, CompanyMemberStatus.ACTIVE);
        return activeMembers.stream()
                .map(CompanyMember::getUser)
                .filter(u -> u != null && u.isActive() && !u.isDeleted())
                .map(u -> InterviewerCandidateDto.builder()
                        .userId(u.getId())
                        .name(u.getName())
                        .email(u.getEmail())
                        .role(u.getRole() != null ? u.getRole().name() : "MEMBER")
                        .build())
                .collect(Collectors.toList());
    }

    private InterviewPlanDto toPlanDto(InterviewPlan plan) {
        List<InterviewPlanRoundDto> roundDtos = plan.getRounds() != null
                ? plan.getRounds().stream().map(this::toRoundDto).collect(Collectors.toList())
                : Collections.emptyList();

        return InterviewPlanDto.builder()
                .id(plan.getId())
                .companyId(plan.getCompanyId())
                .jobId(plan.getJobId())
                .name(plan.getName())
                .description(plan.getDescription())
                .status(plan.getStatus())
                .createdByUserId(plan.getCreatedByUserId())
                .createdAt(plan.getCreatedAt())
                .updatedAt(plan.getUpdatedAt())
                .rounds(roundDtos)
                .build();
    }

    private InterviewPlanRoundDto toRoundDto(InterviewPlanRound round) {
        return InterviewPlanRoundDto.builder()
                .id(round.getId())
                .planId(round.getPlanId())
                .roundName(round.getRoundName())
                .roundType(round.getRoundType())
                .sequenceOrder(round.getSequenceOrder())
                .expectedDurationMinutes(round.getExpectedDurationMinutes())
                .isRequired(round.getIsRequired())
                .objective(round.getObjective())
                .evaluationTemplateKey(round.getEvaluationTemplateKey())
                .createdAt(round.getCreatedAt())
                .updatedAt(round.getUpdatedAt())
                .build();
    }

    private InterviewAssignmentDto toAssignmentDto(InterviewAssignment assignment) {
        User u = assignment.getInterviewer();
        return InterviewAssignmentDto.builder()
                .id(assignment.getId())
                .interviewId(assignment.getInterviewId())
                .companyId(assignment.getCompanyId())
                .interviewerId(assignment.getInterviewerId())
                .interviewerName(u != null ? u.getName() : null)
                .interviewerEmail(u != null ? u.getEmail() : null)
                .role(assignment.getRole())
                .status(assignment.getStatus())
                .assignedByUserId(assignment.getAssignedByUserId())
                .notes(assignment.getNotes())
                .reassignmentReason(assignment.getReassignmentReason())
                .createdAt(assignment.getCreatedAt())
                .updatedAt(assignment.getUpdatedAt())
                .build();
    }

    private InterviewRound mapToInterviewRound(InterviewRoundType type) {
        if (type == null) return InterviewRound.OTHER;
        return switch (type) {
            case RECRUITER_SCREEN, BEHAVIORAL -> InterviewRound.HR;
            case TECHNICAL, SYSTEM_DESIGN, CODING_ASSESSMENT, PANEL -> InterviewRound.TECHNICAL;
            case HIRING_MANAGER -> InterviewRound.MANAGERIAL;
            case FINAL -> InterviewRound.FINAL;
            default -> InterviewRound.OTHER;
        };
    }
}

