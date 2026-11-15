package com.hyrrapp.modules.support.workload.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.workload.dto.*;
import com.hyrrapp.modules.support.workload.service.AgentAvailabilityService;
import com.hyrrapp.modules.support.workload.service.AgentSkillService;
import com.hyrrapp.modules.support.workload.service.AgentWorkloadService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class AgentWorkloadServiceImpl implements AgentWorkloadService {

    private static final Logger log = LoggerFactory.getLogger(AgentWorkloadServiceImpl.class);

    private static final Set<String> ACTIVE_STATUSES = Set.of(
            "OPEN", "IN_PROGRESS", "PENDING_CUSTOMER", "WAITING_EXTERNAL"
    );

    private final AgentAvailabilityService availabilityService;
    private final AgentSkillService skillService;
    private final SupportTicketService supportTicketService;
    private final SupportQueueService supportQueueService;
    private final ObjectMapper objectMapper;

    // Cache of agent's assigned queues from catalog
    private final Map<Long, List<String>> agentQueues = new ConcurrentHashMap<>();

    public AgentWorkloadServiceImpl(
            AgentAvailabilityService availabilityService,
            AgentSkillService skillService,
            @Lazy SupportTicketService supportTicketService,
            @Lazy SupportQueueService supportQueueService,
            ObjectMapper objectMapper) {
        this.availabilityService = availabilityService;
        this.skillService = skillService;
        this.supportTicketService = supportTicketService;
        this.supportQueueService = supportQueueService;
        this.objectMapper = objectMapper;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-workload-availability-skills-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("initialAgentProfiles")) {
                        for (JsonNode profile : root.get("initialAgentProfiles")) {
                            Long userId = profile.get("userId").asLong();
                            if (profile.has("assignedQueues")) {
                                List<String> qList = new ArrayList<>();
                                for (JsonNode q : profile.get("assignedQueues")) {
                                    qList.add(q.asText());
                                }
                                agentQueues.put(userId, qList);
                            }
                        }
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Failed to load agent queue assignments from catalog", e);
        }
    }

    @Override
    public AgentWorkloadDto getAgentWorkload(Long agentUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }

        AgentAvailabilityDto avail = availabilityService.getAgentAvailability(agentUserId);
        List<TicketDto> allTickets = supportTicketService != null ? supportTicketService.getAllTickets() : Collections.emptyList();

        List<TicketDto> agentActiveTickets = allTickets.stream()
                .filter(t -> agentUserId.equals(t.getAssignedAgentId()))
                .filter(t -> t.getStatus() != null && ACTIVE_STATUSES.contains(t.getStatus().toUpperCase()))
                .collect(Collectors.toList());

        Map<String, Integer> statusBreakdown = new TreeMap<>();
        Map<String, Integer> priorityBreakdown = new TreeMap<>();

        for (TicketDto t : agentActiveTickets) {
            String s = t.getStatus() != null ? t.getStatus().toUpperCase() : "UNKNOWN";
            statusBreakdown.put(s, statusBreakdown.getOrDefault(s, 0) + 1);

            String p = t.getPriority() != null ? t.getPriority().toUpperCase() : "NORMAL";
            priorityBreakdown.put(p, priorityBreakdown.getOrDefault(p, 0) + 1);
        }

        int activeCount = agentActiveTickets.size();
        int maxCap = avail.getMaxCapacity() > 0 ? avail.getMaxCapacity() : 5;
        int remainingCap = Math.max(0, maxCap - activeCount);
        double utilization = maxCap > 0 ? Math.round(((double) activeCount / maxCap) * 1000.0) / 10.0 : 0.0;

        List<String> queues = agentQueues.getOrDefault(agentUserId, Collections.emptyList());
        List<AgentSkillDto> skills = skillService.getAgentSkills(agentUserId);

        return new AgentWorkloadDto(
                agentUserId,
                avail.getDisplayName(),
                avail.getEmail(),
                avail.getRole(),
                avail.getCompanyScope(),
                avail.getStatus(),
                avail.getStatusReason(),
                maxCap,
                activeCount,
                remainingCap,
                utilization,
                statusBreakdown,
                priorityBreakdown,
                queues,
                skills
        );
    }

    @Override
    public TeamWorkloadSummaryDto getTeamWorkloadSummary(String companyScope) {
        List<AgentAvailabilityDto> allAvailabilities = availabilityService.getAllAgentAvailabilities(companyScope);
        List<AgentWorkloadDto> agentWorkloads = new ArrayList<>();

        int totalAgents = allAvailabilities.size();
        int availableCount = 0;
        int busyCount = 0;
        int awayCount = 0;
        int offlineCount = 0;
        int totalCapacity = 0;
        int totalAssignedActiveTickets = 0;
        int overCapacityCount = 0;

        for (AgentAvailabilityDto avail : allAvailabilities) {
            AgentWorkloadDto workload = getAgentWorkload(avail.getUserId());
            agentWorkloads.add(workload);

            String status = avail.getStatus() != null ? avail.getStatus().toUpperCase() : "OFFLINE";
            switch (status) {
                case "AVAILABLE" -> availableCount++;
                case "BUSY" -> busyCount++;
                case "AWAY" -> awayCount++;
                default -> offlineCount++;
            }

            totalCapacity += workload.getMaxCapacity();
            totalAssignedActiveTickets += workload.getActiveTicketCount();

            if (workload.getActiveTicketCount() >= workload.getMaxCapacity()) {
                overCapacityCount++;
            }
        }

        double teamUtilization = totalCapacity > 0
                ? Math.round(((double) totalAssignedActiveTickets / totalCapacity) * 1000.0) / 10.0
                : 0.0;

        return new TeamWorkloadSummaryDto(
                totalAgents,
                availableCount,
                busyCount,
                awayCount,
                offlineCount,
                totalCapacity,
                totalAssignedActiveTickets,
                teamUtilization,
                overCapacityCount,
                agentWorkloads
        );
    }

    @Override
    public AssignmentRecommendationDto getAssignmentRecommendations(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }

        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", ticketReference));

        String queueId = ticket.getAssignedQueueId();
        String priority = ticket.getPriority() != null ? ticket.getPriority().toUpperCase() : "MEDIUM";
        String category = ticket.getCategoryName() != null ? ticket.getCategoryName().toUpperCase()
                : (ticket.getCategoryCode() != null ? ticket.getCategoryCode().toUpperCase() : "GENERAL");
        String ticketCompany = ticket.getCompanyId();

        Set<String> requiredSkills = deriveRequiredSkills(ticket);

        List<AgentAvailabilityDto> allAvailabilities = availabilityService.getAllAgentAvailabilities(null);
        List<AgentCandidateDto> candidates = new ArrayList<>();

        for (AgentAvailabilityDto avail : allAvailabilities) {
            Long agentId = avail.getUserId();
            AgentWorkloadDto workload = getAgentWorkload(agentId);

            // Tenant Scope check
            boolean tenantMatch = isTenantCompatible(avail.getCompanyScope(), ticketCompany);

            // Queue Membership check
            boolean isQueueMember = isQueueCompatible(agentId, queueId);

            // Availability eligibility
            String status = avail.getStatus() != null ? avail.getStatus().toUpperCase() : "OFFLINE";
            boolean isOnline = "AVAILABLE".equals(status) || "BUSY".equals(status);
            boolean hasRemainingCap = workload.getRemainingCapacity() > 0;

            boolean eligible = tenantMatch && isQueueMember && isOnline;

            // Skill matching
            List<String> matchedSkills = new ArrayList<>();
            int skillScoreBonus = 0;
            List<AgentSkillDto> agentSkills = skillService.getAgentSkills(agentId);

            for (AgentSkillDto skill : agentSkills) {
                if ("VERIFIED".equalsIgnoreCase(skill.getVerificationStatus()) && requiredSkills.contains(skill.getSkillCode())) {
                    matchedSkills.add(skill.getSkillName() + " (" + skill.getProficiencyLevel() + ")");
                    if ("EXPERT".equalsIgnoreCase(skill.getProficiencyLevel())) {
                        skillScoreBonus += 30;
                    } else if ("INTERMEDIATE".equalsIgnoreCase(skill.getProficiencyLevel())) {
                        skillScoreBonus += 20;
                    } else {
                        skillScoreBonus += 10;
                    }
                }
            }

            int score = 0;
            StringBuilder explanation = new StringBuilder();

            if (!tenantMatch) {
                score = 0;
                explanation.append("Ineligible: Tenant scope restriction (").append(avail.getCompanyScope()).append("). ");
            } else if (!isQueueMember) {
                score = 0;
                explanation.append("Ineligible: Not a member of target queue (").append(queueId).append("). ");
            } else if ("OFFLINE".equals(status) || "AWAY".equals(status)) {
                score = 5;
                explanation.append("Ineligible: Agent is currently ").append(status).append(". ");
            } else {
                // Baseline score by status
                if ("AVAILABLE".equals(status)) {
                    score += 40;
                    explanation.append("Available status (+40). ");
                } else if ("BUSY".equals(status)) {
                    score += 20;
                    explanation.append("Busy status (+20). ");
                }

                // Remaining capacity bonus
                if (hasRemainingCap) {
                    int capBonus = Math.min(25, workload.getRemainingCapacity() * 5);
                    score += capBonus;
                    explanation.append("Available capacity: ").append(workload.getRemainingCapacity()).append(" (+").append(capBonus).append("). ");
                } else {
                    explanation.append("At max capacity (0 capacity bonus). ");
                }

                // Skills bonus
                if (!matchedSkills.isEmpty()) {
                    int cappedSkillBonus = Math.min(35, skillScoreBonus);
                    score += cappedSkillBonus;
                    explanation.append("Verified skills matched: ").append(String.join(", ", matchedSkills)).append(" (+").append(cappedSkillBonus).append("). ");
                } else {
                    explanation.append("No specialized skills matched for this ticket. ");
                }
            }

            score = Math.max(0, Math.min(100, score));

            candidates.add(new AgentCandidateDto(
                    agentId,
                    avail.getDisplayName(),
                    avail.getEmail(),
                    avail.getRole(),
                    avail.getStatus(),
                    workload.getActiveTicketCount(),
                    workload.getMaxCapacity(),
                    workload.getRemainingCapacity(),
                    score,
                    explanation.toString().trim(),
                    !matchedSkills.isEmpty(),
                    matchedSkills,
                    isQueueMember,
                    eligible
            ));
        }

        // Rank candidates:
        // 1. Eligible first
        // 2. Suitability score descending
        // 3. Active tickets ascending (load balancing)
        // 4. Has matching skills first
        // 5. Stable agent ID order
        candidates.sort((c1, c2) -> {
            if (c1.isEligible() != c2.isEligible()) {
                return c1.isEligible() ? -1 : 1;
            }
            if (c1.getSuitabilityScore() != c2.getSuitabilityScore()) {
                return Integer.compare(c2.getSuitabilityScore(), c1.getSuitabilityScore());
            }
            if (c1.getActiveTickets() != c2.getActiveTickets()) {
                return Integer.compare(c1.getActiveTickets(), c2.getActiveTickets());
            }
            if (c1.isHasMatchingSkills() != c2.isHasMatchingSkills()) {
                return c1.isHasMatchingSkills() ? -1 : 1;
            }
            return Long.compare(c1.getAgentUserId(), c2.getAgentUserId());
        });

        AgentCandidateDto topPick = candidates.isEmpty() ? null : candidates.get(0);
        String reason;
        if (topPick != null && topPick.isEligible() && topPick.getSuitabilityScore() > 0) {
            reason = String.format("Recommended %s (Score %d/100) — %s",
                    topPick.getDisplayName(), topPick.getSuitabilityScore(), topPick.getScoreExplanation());
        } else {
            reason = "No fully eligible agent found with capacity and matching queue membership. Manual supervisor triage recommended.";
        }

        return new AssignmentRecommendationDto(
                ticket.getPublicReference(),
                queueId,
                priority,
                category,
                topPick,
                candidates,
                reason,
                Instant.now()
        );
    }

    private boolean isTenantCompatible(String agentCompanyScope, String ticketCompanyId) {
        if (agentCompanyScope == null || agentCompanyScope.isBlank() || "GLOBAL".equalsIgnoreCase(agentCompanyScope)) {
            return true;
        }
        if (ticketCompanyId == null || ticketCompanyId.isBlank()) {
            return true;
        }
        return agentCompanyScope.equalsIgnoreCase(ticketCompanyId);
    }

    private boolean isQueueCompatible(Long agentId, String queueId) {
        if (queueId == null || queueId.isBlank()) {
            return true; // unqueued tickets can be assigned to any agent
        }
        List<String> queues = agentQueues.get(agentId);
        if (queues != null && queues.contains(queueId)) {
            return true;
        }
        if (supportQueueService != null) {
            try {
                return supportQueueService.isUserMemberOfQueue(queueId, agentId);
            } catch (Exception ignored) {}
        }
        return false;
    }

    private Set<String> deriveRequiredSkills(TicketDto ticket) {
        Set<String> skills = new HashSet<>();
        String cat = (ticket.getCategoryName() != null ? ticket.getCategoryName() : (ticket.getCategoryCode() != null ? ticket.getCategoryCode() : "")).toUpperCase();
        String title = ticket.getSubject() != null ? ticket.getSubject().toUpperCase() : "";
        String desc = ticket.getDescription() != null ? ticket.getDescription().toUpperCase() : "";
        String priority = ticket.getPriority() != null ? ticket.getPriority().toUpperCase() : "";

        if (cat.contains("BILLING") || title.contains("BILL") || title.contains("PAYMENT") || desc.contains("STRIPE") || desc.contains("INVOICE")) {
            skills.add("SKILL-BILLING-PAYMENTS");
        }
        if (cat.contains("AUTH") || title.contains("SSO") || title.contains("LOGIN") || desc.contains("SAML") || desc.contains("OAUTH")) {
            skills.add("SKILL-AUTH-SECURITY");
        }
        if (cat.contains("API") || title.contains("API") || desc.contains("ENDPOINT") || desc.contains("WEBHOOK")) {
            skills.add("SKILL-API-INTEGRATIONS");
        }
        if (cat.contains("DATABASE") || title.contains("DATABASE") || desc.contains("LATENCY") || desc.contains("QUERY") || desc.contains("POSTGRES")) {
            skills.add("SKILL-DATABASE-PERF");
        }
        if ("URGENT".equals(priority) || (ticket.getCompanyId() != null && !ticket.getCompanyId().isBlank())) {
            skills.add("SKILL-VIP-ENTERPRISE");
        }

        if (skills.isEmpty()) {
            skills.add("SKILL-GENERAL-TRIAGE");
        }
        return skills;
    }
}
