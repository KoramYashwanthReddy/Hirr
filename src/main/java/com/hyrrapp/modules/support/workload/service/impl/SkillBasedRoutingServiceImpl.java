package com.hyrrapp.modules.support.workload.service.impl;

import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.assignment.dto.AssignTicketRequest;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.department.dto.SupportDepartmentDto;
import com.hyrrapp.modules.support.department.service.SupportDepartmentService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.entity.SupportRoutingDecisionEntity;
import com.hyrrapp.modules.support.workload.entity.SupportRoutingPolicyEntity;
import com.hyrrapp.modules.support.workload.repository.SupportRoutingDecisionRepository;
import com.hyrrapp.modules.support.workload.repository.SupportRoutingPolicyRepository;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import com.hyrrapp.modules.support.workload.service.SkillBasedRoutingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SkillBasedRoutingServiceImpl implements SkillBasedRoutingService {

    private final SupportRoutingPolicyRepository policyRepository;
    private final SupportRoutingDecisionRepository decisionRepository;
    private final SupportTicketService ticketService;
    private final SupportQueueService queueService;
    private final SupportTeamService teamService;
    private final SupportDepartmentService departmentService;
    private final AgentAvailabilityService availabilityService;
    private final AgentSkillService skillService;
    private final AgentWorkloadService workloadService;
    private final SupportAssignmentService assignmentService;

    @Override
    @Transactional(readOnly = true)
    public List<RoutingPolicyDto> listPolicies(String departmentId, String queueId, Boolean activeOnly, String companyScope) {
        List<SupportRoutingPolicyEntity> entities = policyRepository.findAll();

        return entities.stream()
                .filter(p -> departmentId == null || departmentId.isBlank() || departmentId.equalsIgnoreCase(p.getDepartmentId()))
                .filter(p -> queueId == null || queueId.isBlank() || queueId.equalsIgnoreCase(p.getQueueId()))
                .filter(p -> activeOnly == null || !activeOnly || p.isActive())
                .filter(p -> isScopeCompatible(p.getScopeType(), p.getScopeId(), companyScope))
                .map(this::mapToPolicyDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<RoutingPolicyDto> getPolicyById(String policyId) {
        return policyRepository.findByPolicyId(policyId).map(this::mapToPolicyDto);
    }

    @Override
    @Transactional
    public RoutingPolicyDto createPolicy(CreateRoutingPolicyRequest request, String actor) {
        String policyId = "POL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String skillsStr = request.getRequiredSkills() != null ? String.join(",", request.getRequiredSkills()) : "";

        SupportRoutingPolicyEntity entity = SupportRoutingPolicyEntity.builder()
                .policyId(policyId)
                .name(request.getName())
                .description(request.getDescription())
                .departmentId(request.getDepartmentId())
                .queueId(request.getQueueId())
                .requiredSkills(skillsStr)
                .minimumProficiency(request.getMinimumProficiency() != null ? request.getMinimumProficiency() : "INTERMEDIATE")
                .maxUtilizationThreshold(request.getMaxUtilizationThreshold())
                .matchUrgencyPriority(request.isMatchUrgencyPriority())
                .active(request.isActive())
                .scopeType(request.getScopeType() != null ? request.getScopeType() : "GLOBAL")
                .scopeId(request.getScopeId())
                .createdBy(actor)
                .updatedBy(actor)
                .build();

        SupportRoutingPolicyEntity saved = policyRepository.save(entity);
        log.info("Created skill-based routing policy {} ({}) by {}", saved.getPolicyId(), saved.getName(), actor);
        return mapToPolicyDto(saved);
    }

    @Override
    @Transactional
    public Optional<RoutingPolicyDto> updatePolicy(String policyId, UpdateRoutingPolicyRequest request, String actor) {
        return policyRepository.findByPolicyId(policyId).map(entity -> {
            if (request.getName() != null) entity.setName(request.getName());
            if (request.getDescription() != null) entity.setDescription(request.getDescription());
            if (request.getDepartmentId() != null) entity.setDepartmentId(request.getDepartmentId());
            if (request.getQueueId() != null) entity.setQueueId(request.getQueueId());
            if (request.getRequiredSkills() != null) {
                entity.setRequiredSkills(String.join(",", request.getRequiredSkills()));
            }
            if (request.getMinimumProficiency() != null) entity.setMinimumProficiency(request.getMinimumProficiency());
            if (request.getMaxUtilizationThreshold() != null) entity.setMaxUtilizationThreshold(request.getMaxUtilizationThreshold());
            if (request.getMatchUrgencyPriority() != null) entity.setMatchUrgencyPriority(request.getMatchUrgencyPriority());
            if (request.getActive() != null) entity.setActive(request.getActive());
            entity.setUpdatedBy(actor);

            SupportRoutingPolicyEntity saved = policyRepository.save(entity);
            log.info("Updated routing policy {} by {}", saved.getPolicyId(), actor);
            return mapToPolicyDto(saved);
        });
    }

    @Override
    @Transactional
    public Optional<RoutingPolicyDto> updatePolicyStatus(String policyId, boolean active, String actor) {
        return policyRepository.findByPolicyId(policyId).map(entity -> {
            entity.setActive(active);
            entity.setUpdatedBy(actor);
            SupportRoutingPolicyEntity saved = policyRepository.save(entity);
            log.info("Updated routing policy {} status to {} by {}", saved.getPolicyId(), active, actor);
            return mapToPolicyDto(saved);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public RoutingPreviewResultDto previewRouting(RoutingPreviewRequest request, String companyScope) {
        if (request.getTicketReference() == null || request.getTicketReference().isBlank()) {
            throw new BadRequestException("ticketReference is required");
        }

        TicketDto ticket = ticketService.findTicketByReference(request.getTicketReference().trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", request.getTicketReference()));

        SupportRoutingPolicyEntity policy = resolveApplicablePolicy(ticket, request.getPreferredPolicyId(), request.getTargetQueueId());
        List<RoutingCandidateEvaluationDto> evaluations = evaluateCandidates(ticket, policy, companyScope);

        // Determine outcome
        String outcome;
        RoutingCandidateEvaluationDto topCandidate = null;

        List<RoutingCandidateEvaluationDto> eligible = evaluations.stream()
                .filter(RoutingCandidateEvaluationDto::isEligible)
                .collect(Collectors.toList());

        if (!eligible.isEmpty()) {
            topCandidate = eligible.get(0);
            outcome = "ASSIGNED";
        } else {
            boolean hasSkillShortage = evaluations.stream().anyMatch(e -> e.getMissingSkills() != null && !e.getMissingSkills().isEmpty());
            boolean allAtCap = evaluations.stream().anyMatch(e -> e.getRemainingCapacity() <= 0);

            if (hasSkillShortage) {
                outcome = "REQUIRED_SKILL_UNAVAILABLE";
            } else if (allAtCap) {
                outcome = "ALL_AGENTS_AT_CAPACITY";
            } else {
                outcome = "NO_ELIGIBLE_AGENT";
            }
        }

        List<String> requiredSkills = parseSkillsList(policy != null ? policy.getRequiredSkills() : null);

        return RoutingPreviewResultDto.builder()
                .ticketReference(ticket.getPublicReference())
                .ticketSubject(ticket.getSubject())
                .ticketPriority(ticket.getPriority())
                .categoryName(ticket.getCategoryName())
                .currentQueueId(ticket.getAssignedQueueId())
                .currentQueueName(ticket.getAssignedQueueName())
                .currentAssigneeId(ticket.getAssignedAgentId())
                .currentAssigneeName(ticket.getAssignedAgentName())
                .applicablePolicyId(policy != null ? policy.getPolicyId() : "DEFAULT")
                .applicablePolicyName(policy != null ? policy.getName() : "Standard Balanced Workload Policy")
                .requiredSkills(requiredSkills)
                .minimumProficiency(policy != null ? policy.getMinimumProficiency() : "INTERMEDIATE")
                .recommendedOutcome(outcome)
                .topCandidate(topCandidate)
                .rankedCandidates(evaluations)
                .summaryRationale(topCandidate != null ?
                        "Candidate " + topCandidate.getAgentName() + " selected with score " + topCandidate.getOverallScore() + " (utilization: " + topCandidate.getUtilizationPercentage() + "%)" :
                        "No eligible candidate found: " + outcome)
                .build();
    }

    @Override
    @Transactional
    public ExecuteRoutingResultDto executeRouting(String ticketReference, String actor, String companyScope) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new BadRequestException("ticketReference is required");
        }

        TicketDto ticket = ticketService.findTicketByReference(ticketReference.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", ticketReference));

        RoutingPreviewResultDto preview = previewRouting(RoutingPreviewRequest.builder().ticketReference(ticketReference).build(), companyScope);
        String decisionId = "DEC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        if ("ASSIGNED".equalsIgnoreCase(preview.getRecommendedOutcome()) && preview.getTopCandidate() != null) {
            RoutingCandidateEvaluationDto top = preview.getTopCandidate();

            try {
                // Execute assignment through authoritative SupportAssignmentService
                AssignTicketRequest assignReq = new AssignTicketRequest();
                assignReq.setAgentUserId(top.getAgentUserId());
                assignReq.setReason("Automated Skill-Based Routing via " + preview.getApplicablePolicyName());
                assignmentService.assignTicket(
                        ticket.getPublicReference(),
                        assignReq,
                        1L,
                        actor != null ? actor : "ROUTING_ENGINE"
                );

                // Persist decision audit record
                SupportRoutingDecisionEntity decision = SupportRoutingDecisionEntity.builder()
                        .decisionId(decisionId)
                        .ticketReference(ticket.getPublicReference())
                        .policyId(preview.getApplicablePolicyId())
                        .policyName(preview.getApplicablePolicyName())
                        .selectedAgentId(top.getAgentUserId())
                        .selectedAgentEmail(top.getAgentEmail())
                        .previousAgentId(ticket.getAssignedAgentId())
                        .assignedQueueId(ticket.getAssignedQueueId())
                        .outcome("ASSIGNED")
                        .reason("Assigned to " + top.getAgentName() + " (" + top.getAgentEmail() + ") - score: " + top.getOverallScore())
                        .candidateCount(preview.getRankedCandidates().size())
                        .topCandidateScore(BigDecimal.valueOf(top.getOverallScore()).setScale(2, RoundingMode.HALF_UP))
                        .scoreSummary(top.getRationale())
                        .actor(actor != null ? actor : "ROUTING_ENGINE")
                        .correlationId(UUID.randomUUID().toString())
                        .build();

                decisionRepository.save(decision);
                log.info("Ticket {} successfully routed to agent {} ({}) by {}", ticket.getPublicReference(), top.getAgentUserId(), top.getAgentEmail(), actor);

                return ExecuteRoutingResultDto.builder()
                        .success(true)
                        .decisionId(decisionId)
                        .ticketReference(ticket.getPublicReference())
                        .outcome("ASSIGNED")
                        .assignedAgentId(top.getAgentUserId())
                        .assignedAgentEmail(top.getAgentEmail())
                        .assignedAgentName(top.getAgentName())
                        .assignedQueueId(ticket.getAssignedQueueId())
                        .assignedQueueName(ticket.getAssignedQueueName())
                        .policyId(preview.getApplicablePolicyId())
                        .policyName(preview.getApplicablePolicyName())
                        .reason("Successfully assigned to qualified specialist")
                        .timestamp(java.time.LocalDateTime.now())
                        .build();
            } catch (Exception ex) {
                log.error("Failed to commit ticket assignment for {}: {}", ticket.getPublicReference(), ex.getMessage(), ex);
                return ExecuteRoutingResultDto.builder()
                        .success(false)
                        .decisionId(decisionId)
                        .ticketReference(ticket.getPublicReference())
                        .outcome("MANUAL_INTERVENTION_REQUIRED")
                        .reason("Assignment transaction failure: " + ex.getMessage())
                        .timestamp(java.time.LocalDateTime.now())
                        .build();
            }
        } else {
            // No assignment executed
            SupportRoutingDecisionEntity decision = SupportRoutingDecisionEntity.builder()
                    .decisionId(decisionId)
                    .ticketReference(ticket.getPublicReference())
                    .policyId(preview.getApplicablePolicyId())
                    .policyName(preview.getApplicablePolicyName())
                    .previousAgentId(ticket.getAssignedAgentId())
                    .assignedQueueId(ticket.getAssignedQueueId())
                    .outcome(preview.getRecommendedOutcome())
                    .reason(preview.getSummaryRationale())
                    .candidateCount(preview.getRankedCandidates().size())
                    .actor(actor != null ? actor : "ROUTING_ENGINE")
                    .correlationId(UUID.randomUUID().toString())
                    .build();

            decisionRepository.save(decision);
            log.warn("Ticket {} routing evaluation yielded {}: {}", ticket.getPublicReference(), preview.getRecommendedOutcome(), preview.getSummaryRationale());

            return ExecuteRoutingResultDto.builder()
                    .success(false)
                    .decisionId(decisionId)
                    .ticketReference(ticket.getPublicReference())
                    .outcome(preview.getRecommendedOutcome())
                    .policyId(preview.getApplicablePolicyId())
                    .policyName(preview.getApplicablePolicyName())
                    .reason(preview.getSummaryRationale())
                    .timestamp(java.time.LocalDateTime.now())
                    .build();
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<RoutingDecisionRecordDto> getRoutingDecisions(String ticketReference, String outcome, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(0, page), size > 0 ? size : 20);
        List<SupportRoutingDecisionEntity> list;

        if (ticketReference != null && !ticketReference.isBlank()) {
            list = decisionRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference.trim().toUpperCase());
        } else if (outcome != null && !outcome.isBlank()) {
            list = decisionRepository.findByOutcomeOrderByCreatedAtDesc(outcome.trim().toUpperCase(), pageable);
        } else {
            list = decisionRepository.findAllByOrderByCreatedAtDesc(pageable);
        }

        return list.stream().map(this::mapToDecisionDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<SkillCoverageReportDto> getSkillCoverage(String companyScope) {
        List<SupportSkillDto> allSkills = skillService.getAllSkills(companyScope);
        List<AgentAvailabilityDto> allAvailabilities = availabilityService.getAllAgentAvailabilities(companyScope);
        List<SupportRoutingPolicyEntity> policies = policyRepository.findByActiveTrue();

        List<SkillCoverageReportDto> report = new ArrayList<>();

        for (SupportSkillDto s : allSkills) {
            int verifiedCount = 0;
            int availableCount = 0;
            int totalCap = 0;
            int activeLoad = 0;

            for (AgentAvailabilityDto a : allAvailabilities) {
                var agentSkills = skillService.getAgentSkills(a.getUserId());
                boolean hasVerified = agentSkills.stream()
                        .anyMatch(ask -> s.getSkillCode().equalsIgnoreCase(ask.getSkillCode()) && "VERIFIED".equalsIgnoreCase(ask.getVerificationStatus()));

                if (hasVerified) {
                    verifiedCount++;
                    if ("AVAILABLE".equalsIgnoreCase(a.getStatus())) {
                        availableCount++;
                    }
                    totalCap += (a.getMaxCapacity() > 0 ? a.getMaxCapacity() : 5);
                    AgentWorkloadDto wl = workloadService.getAgentWorkload(a.getUserId());
                    activeLoad += wl.getActiveTicketCount();
                }
            }

            List<String> coveredQueues = policies.stream()
                    .filter(p -> p.getRequiredSkills() != null && p.getRequiredSkills().contains(s.getSkillCode()))
                    .map(SupportRoutingPolicyEntity::getQueueId)
                    .filter(Objects::nonNull)
                    .distinct()
                    .collect(Collectors.toList());

            double coverageRatio = totalCap > 0 ? Math.round(((double) (totalCap - activeLoad) / totalCap) * 100.0) / 100.0 : 0.0;
            boolean shortage = verifiedCount == 0 || availableCount == 0 || (totalCap > 0 && activeLoad >= totalCap);

            report.add(SkillCoverageReportDto.builder()
                    .skillCode(s.getSkillCode())
                    .skillName(s.getSkillName())
                    .totalVerifiedAgents(verifiedCount)
                    .availableAgents(availableCount)
                    .totalCapacity(totalCap)
                    .activeWorkload(activeLoad)
                    .coverageRatio(coverageRatio)
                    .coveredQueues(coveredQueues)
                    .shortageDetected(shortage)
                    .build());
        }

        return report;
    }

    // =========================================================================
    // Internal Evaluation & Ranking Algorithms
    // =========================================================================

    private SupportRoutingPolicyEntity resolveApplicablePolicy(TicketDto ticket, String preferredPolicyId, String targetQueueId) {
        if (preferredPolicyId != null && !preferredPolicyId.isBlank()) {
            Optional<SupportRoutingPolicyEntity> p = policyRepository.findByPolicyId(preferredPolicyId);
            if (p.isPresent() && p.get().isActive()) return p.get();
        }

        String queueId = targetQueueId != null && !targetQueueId.isBlank() ? targetQueueId : ticket.getAssignedQueueId();
        if (queueId != null && !queueId.isBlank()) {
            Optional<SupportRoutingPolicyEntity> queuePolicy = policyRepository.findFirstByQueueIdAndActiveTrue(queueId);
            if (queuePolicy.isPresent()) return queuePolicy.get();
        }

        if (ticket.getAssignedTeamId() != null) {
            Optional<SupportTeamDto> team = teamService.getTeamById(ticket.getAssignedTeamId());
            if (team.isPresent() && team.get().getDepartmentId() != null) {
                Optional<SupportRoutingPolicyEntity> deptPolicy = policyRepository.findFirstByDepartmentIdAndActiveTrue(team.get().getDepartmentId());
                if (deptPolicy.isPresent()) return deptPolicy.get();
            }
        }

        // Return first active global policy or null
        return policyRepository.findByActiveTrue().stream().findFirst().orElse(null);
    }

    private List<RoutingCandidateEvaluationDto> evaluateCandidates(TicketDto ticket, SupportRoutingPolicyEntity policy, String companyScope) {
        List<AgentAvailabilityDto> allAvailabilities = availabilityService.getAllAgentAvailabilities(companyScope);
        List<String> requiredSkills = parseSkillsList(policy != null ? policy.getRequiredSkills() : null);
        String minProf = policy != null && policy.getMinimumProficiency() != null ? policy.getMinimumProficiency() : "INTERMEDIATE";
        int maxUtilThreshold = policy != null ? policy.getMaxUtilizationThreshold() : 85;

        List<RoutingCandidateEvaluationDto> evaluations = new ArrayList<>();

        for (AgentAvailabilityDto avail : allAvailabilities) {
            Long agentId = avail.getUserId();
            AgentWorkloadDto workload = workloadService.getAgentWorkload(agentId);
            List<AgentSkillDto> agentSkills = skillService.getAgentSkills(agentId);

            boolean eligible = true;
            StringBuilder ineligibilityReason = new StringBuilder();
            StringBuilder rationale = new StringBuilder();
            double score = 0.0;

            // 1. Availability check
            String status = avail.getStatus() != null ? avail.getStatus().toUpperCase() : "OFFLINE";
            if (!"AVAILABLE".equals(status) && !"BUSY".equals(status)) {
                eligible = false;
                ineligibilityReason.append("Agent is currently ").append(status).append("; ");
            } else {
                score += "AVAILABLE".equals(status) ? 30.0 : 15.0;
                rationale.append("Status ").append(status).append(" (+").append("AVAILABLE".equals(status) ? "30" : "15").append("); ");
            }

            // 2. Capacity check
            int remainingCap = workload.getRemainingCapacity();
            if (remainingCap <= 0) {
                eligible = false;
                ineligibilityReason.append("Agent is at maximum capacity (").append(workload.getActiveTicketCount()).append("/").append(workload.getMaxCapacity()).append("); ");
            } else if (workload.getUtilizationPercent() >= maxUtilThreshold) {
                eligible = false;
                ineligibilityReason.append("Utilization ").append(workload.getUtilizationPercent()).append("% exceeds threshold (").append(maxUtilThreshold).append("%); ");
            } else {
                // Workload balancing component: lower utilization gives higher score (up to 40 points)
                double balanceScore = Math.max(0.0, (100.0 - workload.getUtilizationPercent()) * 0.4);
                score += balanceScore;
                rationale.append("Workload balance score (+").append(Math.round(balanceScore)).append("); ");
            }

            // 3. Required skills check
            List<String> matched = new ArrayList<>();
            List<String> missing = new ArrayList<>();

            for (String reqSkill : requiredSkills) {
                Optional<AgentSkillDto> match = agentSkills.stream()
                        .filter(s -> reqSkill.equalsIgnoreCase(s.getSkillCode()) && "VERIFIED".equalsIgnoreCase(s.getVerificationStatus()))
                        .findFirst();

                if (match.isPresent()) {
                    AgentSkillDto s = match.get();
                    if (isProficiencySufficient(s.getProficiencyLevel(), minProf)) {
                        matched.add(s.getSkillCode() + " (" + s.getProficiencyLevel() + ")");
                        score += proficiencyBonus(s.getProficiencyLevel());
                        rationale.append("Verified ").append(s.getSkillCode()).append(" [").append(s.getProficiencyLevel()).append("]; ");
                    } else {
                        missing.add(reqSkill + " (insufficient proficiency: " + s.getProficiencyLevel() + " < " + minProf + ")");
                    }
                } else {
                    missing.add(reqSkill);
                }
            }

            if (!missing.isEmpty()) {
                eligible = false;
                ineligibilityReason.append("Missing required verified skills: ").append(String.join(", ", missing)).append("; ");
            }

            // 4. SLA urgency / Priority bonus
            if (policy != null && policy.isMatchUrgencyPriority()) {
                String pri = ticket.getPriority() != null ? ticket.getPriority().toUpperCase() : "MEDIUM";
                if ("CRITICAL".equals(pri) || "URGENT".equals(pri)) {
                    if (hasExpertSkill(agentSkills, requiredSkills)) {
                        score += 15.0;
                        rationale.append("Critical priority expert specialist bonus (+15); ");
                    }
                }
            }

            evaluations.add(RoutingCandidateEvaluationDto.builder()
                    .agentUserId(agentId)
                    .agentName(avail.getDisplayName())
                    .agentEmail(avail.getEmail())
                    .teamName(workload.getRole())
                    .departmentName("Support Operations")
                    .eligible(eligible)
                    .currentWorkload(workload.getActiveTicketCount())
                    .maxCapacity(workload.getMaxCapacity())
                    .remainingCapacity(remainingCap)
                    .utilizationPercentage(workload.getUtilizationPercent())
                    .overallScore(Math.round(score * 100.0) / 100.0)
                    .matchedSkills(matched)
                    .missingSkills(missing)
                    .rationale(rationale.toString())
                    .ineligibilityReason(!eligible ? ineligibilityReason.toString().trim() : null)
                    .build());
        }

        // Deterministic sorting:
        // 1. Eligible first
        // 2. Overall score descending
        // 3. Utilization percentage ascending (least loaded agent first)
        // 4. Deterministic tie-breaker on agentUserId ascending
        evaluations.sort(Comparator
                .comparing(RoutingCandidateEvaluationDto::isEligible).reversed()
                .thenComparing(RoutingCandidateEvaluationDto::getOverallScore, Comparator.reverseOrder())
                .thenComparing(RoutingCandidateEvaluationDto::getUtilizationPercentage)
                .thenComparing(RoutingCandidateEvaluationDto::getAgentUserId));

        return evaluations;
    }

    private boolean isProficiencySufficient(String actual, String minimum) {
        return proficiencyRank(actual) >= proficiencyRank(minimum);
    }

    private int proficiencyRank(String prof) {
        if (prof == null) return 0;
        return switch (prof.toUpperCase()) {
            case "EXPERT" -> 4;
            case "ADVANCED" -> 3;
            case "INTERMEDIATE" -> 2;
            case "BEGINNER" -> 1;
            default -> 0;
        };
    }

    private double proficiencyBonus(String prof) {
        if (prof == null) return 10.0;
        return switch (prof.toUpperCase()) {
            case "EXPERT" -> 25.0;
            case "ADVANCED" -> 20.0;
            case "INTERMEDIATE" -> 15.0;
            default -> 10.0;
        };
    }

    private boolean hasExpertSkill(List<AgentSkillDto> agentSkills, List<String> requiredSkills) {
        if (agentSkills == null || requiredSkills == null) return false;
        return agentSkills.stream()
                .anyMatch(s -> "EXPERT".equalsIgnoreCase(s.getProficiencyLevel()) && requiredSkills.contains(s.getSkillCode()));
    }

    private List<String> parseSkillsList(String commaSeparated) {
        if (commaSeparated == null || commaSeparated.isBlank()) return Collections.emptyList();
        return Arrays.stream(commaSeparated.split(","))
                .map(String::trim)
                .filter(s -> !s.isBlank())
                .collect(Collectors.toList());
    }

    private boolean isScopeCompatible(String policyScopeType, String policyScopeId, String companyScope) {
        if ("GLOBAL".equalsIgnoreCase(policyScopeType) || companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
            return true;
        }
        return policyScopeId != null && policyScopeId.equalsIgnoreCase(companyScope);
    }

    private RoutingPolicyDto mapToPolicyDto(SupportRoutingPolicyEntity entity) {
        return RoutingPolicyDto.builder()
                .policyId(entity.getPolicyId())
                .name(entity.getName())
                .description(entity.getDescription())
                .departmentId(entity.getDepartmentId())
                .departmentName(entity.getDepartmentId())
                .queueId(entity.getQueueId())
                .queueName(entity.getQueueId())
                .requiredSkills(parseSkillsList(entity.getRequiredSkills()))
                .minimumProficiency(entity.getMinimumProficiency())
                .maxUtilizationThreshold(entity.getMaxUtilizationThreshold())
                .matchUrgencyPriority(entity.isMatchUrgencyPriority())
                .active(entity.isActive())
                .scopeType(entity.getScopeType())
                .scopeId(entity.getScopeId())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private RoutingDecisionRecordDto mapToDecisionDto(SupportRoutingDecisionEntity entity) {
        return RoutingDecisionRecordDto.builder()
                .decisionId(entity.getDecisionId())
                .ticketReference(entity.getTicketReference())
                .policyId(entity.getPolicyId())
                .policyName(entity.getPolicyName())
                .selectedAgentId(entity.getSelectedAgentId())
                .selectedAgentEmail(entity.getSelectedAgentEmail())
                .previousAgentId(entity.getPreviousAgentId())
                .assignedQueueId(entity.getAssignedQueueId())
                .assignedDepartmentId(entity.getAssignedDepartmentId())
                .outcome(entity.getOutcome())
                .reason(entity.getReason())
                .candidateCount(entity.getCandidateCount())
                .topCandidateScore(entity.getTopCandidateScore())
                .scoreSummary(entity.getScoreSummary())
                .actor(entity.getActor())
                .correlationId(entity.getCorrelationId())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
