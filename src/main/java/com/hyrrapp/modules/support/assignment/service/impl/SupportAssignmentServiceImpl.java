package com.hyrrapp.modules.support.assignment.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.assignment.dto.*;
import com.hyrrapp.modules.support.assignment.service.SupportAssignmentService;
import com.hyrrapp.modules.support.queue.dto.SupportQueueDto;
import com.hyrrapp.modules.support.queue.service.SupportQueueService;
import com.hyrrapp.modules.support.queue.service.SupportRoutingService;
import com.hyrrapp.modules.support.team.dto.SupportTeamDto;
import com.hyrrapp.modules.support.team.service.SupportTeamService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Collectors;

@Service
public class SupportAssignmentServiceImpl implements SupportAssignmentService {

    private static final Logger log = LoggerFactory.getLogger(SupportAssignmentServiceImpl.class);

    private final ObjectMapper objectMapper;
    private final SupportTicketService supportTicketService;
    private final SupportQueueService supportQueueService;
    private final SupportRoutingService supportRoutingService;
    private final TicketHistoryService ticketHistoryService;

    @Autowired(required = false)
    private SupportTeamService supportTeamService;

    // In-memory repositories
    private final Map<Long, EligibleAgentDto> eligibleAgentsById = new ConcurrentHashMap<>();
    private final Map<String, List<TicketOwnershipRecordDto>> ownershipHistoryByTicket = new ConcurrentHashMap<>();

    public SupportAssignmentServiceImpl(ObjectMapper objectMapper,
                                       @Lazy SupportTicketService supportTicketService,
                                       SupportQueueService supportQueueService,
                                       SupportRoutingService supportRoutingService,
                                       TicketHistoryService ticketHistoryService) {
        this(objectMapper, supportTicketService, supportQueueService, supportRoutingService, ticketHistoryService, null);
    }

    @Autowired
    public SupportAssignmentServiceImpl(ObjectMapper objectMapper,
                                       @Lazy SupportTicketService supportTicketService,
                                       SupportQueueService supportQueueService,
                                       SupportRoutingService supportRoutingService,
                                       TicketHistoryService ticketHistoryService,
                                       @Autowired(required = false) SupportTeamService supportTeamService) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.supportQueueService = supportQueueService;
        this.supportRoutingService = supportRoutingService;
        this.ticketHistoryService = ticketHistoryService;
        this.supportTeamService = supportTeamService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-agent-ownership-transfer-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    JsonNode agentsNode = root.get("standardEligibleAgents");
                    if (agentsNode != null && agentsNode.isArray()) {
                        for (JsonNode aNode : agentsNode) {
                            Long userId = aNode.path("userId").asLong();
                            String email = aNode.path("email").asText();
                            String displayName = aNode.path("displayName").asText();
                            String role = aNode.path("role").asText();
                            String companyScope = aNode.path("companyScope").asText("GLOBAL");
                            boolean active = aNode.path("active").asBoolean(true);

                            List<String> queues = new ArrayList<>();
                            if (aNode.has("assignedQueues") && aNode.get("assignedQueues").isArray()) {
                                for (JsonNode q : aNode.get("assignedQueues")) {
                                    queues.add(q.asText());
                                }
                            }

                            eligibleAgentsById.put(userId, new EligibleAgentDto(
                                    userId, email, displayName, role, companyScope, active, queues
                            ));
                        }
                    }
                }
            }
            log.info("Initialized {} eligible support agents from catalog", eligibleAgentsById.size());
        } catch (Exception e) {
            log.error("Failed to initialize eligible agents catalog", e);
        }
    }

    @Override
    public CurrentAssignmentDto getCurrentAssignment(String ticketReference) {
        TicketDto ticket = resolveTicket(ticketReference);
        return new CurrentAssignmentDto(
                ticket.getPublicReference(),
                ticket.getAssignedAgentId(),
                ticket.getAssignedAgentName(),
                ticket.getAssignedAgentEmail(),
                ticket.getAssignedQueueId(),
                ticket.getAssignedQueueName(),
                ticket.getAssignedTeamId(),
                ticket.getAssignedTeamName(),
                ticket.getAssignedAt(),
                ticket.getVersion()
        );
    }

    @Override
    public synchronized CurrentAssignmentDto assignTicket(String ticketReference, AssignTicketRequest request, Long actorUserId, String actorEmail) {
        TicketDto ticket = resolveTicket(ticketReference);

        // Optimistic Concurrency Check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(ticket.getVersion())) {
            throw new IllegalStateException("Ticket version conflict: expected " + request.getExpectedVersion() + " but was " + ticket.getVersion());
        }

        EligibleAgentDto targetAgent = resolveEligibleAgent(request.getAgentUserId());

        // Validate Team Scope if target team specified
        String targetTeamId = request.getTargetTeamId() != null && !request.getTargetTeamId().isBlank()
                ? request.getTargetTeamId().trim()
                : ticket.getAssignedTeamId();

        if (targetTeamId != null && supportTeamService != null) {
            SupportTeamDto targetTeam = supportTeamService.getTeamById(targetTeamId)
                    .orElseThrow(() -> new ResourceNotFoundException("SupportTeam", "teamId", targetTeamId));
            if (!"ACTIVE".equalsIgnoreCase(targetTeam.getStatus())) {
                throw new IllegalStateException("Cannot assign ticket to inactive or archived team '" + targetTeamId + "'");
            }

            // Company boundary check for team
            if ("COMPANY".equalsIgnoreCase(targetTeam.getScopeType())
                    && targetTeam.getScopeId() != null
                    && ticket.getCompanyId() != null
                    && !targetTeam.getScopeId().equalsIgnoreCase(ticket.getCompanyId())) {
                throw new AccessDeniedException("Target team belongs to company '" + targetTeam.getScopeId()
                        + "' which does not match ticket company '" + ticket.getCompanyId() + "'");
            }

            // Verify target agent is an active member of target team
            if (!supportTeamService.isUserMemberOfTeam(targetAgent.getUserId(), targetTeamId)) {
                throw new AccessDeniedException("Agent '" + targetAgent.getDisplayName()
                        + "' is not an active member of team '" + targetTeam.getName() + "' (" + targetTeamId + ")");
            }
        }

        // Idempotency check: Already assigned to target agent and team
        if (targetAgent.getUserId().equals(ticket.getAssignedAgentId())
                && Objects.equals(targetTeamId, ticket.getAssignedTeamId())) {
            return getCurrentAssignment(ticketReference);
        }

        // Validate Queue Membership of Target Agent
        validateAgentQueueEligibility(targetAgent, ticket.getAssignedQueueId());

        // Validate Tenant Scope Isolation
        validateTenantScope(targetAgent, ticket);

        Long prevAgentId = ticket.getAssignedAgentId();
        String prevAgentEmail = ticket.getAssignedAgentEmail();
        String prevAgentName = ticket.getAssignedAgentName();
        String queueId = ticket.getAssignedQueueId();
        String prevTeamId = ticket.getAssignedTeamId();

        // Mutate ticket state
        ticket.setAssignedAgentId(targetAgent.getUserId());
        ticket.setAssignedAgentEmail(targetAgent.getEmail());
        ticket.setAssignedAgentName(targetAgent.getDisplayName());
        ticket.setAssignedAt(Instant.now());
        if (targetTeamId != null) {
            ticket.setAssignedTeamId(targetTeamId);
            if (supportTeamService != null) {
                supportTeamService.getTeamById(targetTeamId).ifPresent(t -> ticket.setAssignedTeamName(t.getName()));
            }
        }
        ticket.setVersion(ticket.getVersion() + 1);
        ticket.setUpdatedAt(Instant.now());

        String opType = prevAgentId == null ? "ASSIGN" : "REASSIGN";
        String reason = request.getReason() != null ? request.getReason().trim() : (prevAgentId == null ? "Initial agent assignment" : "Reassigned to another agent");

        recordOwnershipEvent(ticket, prevAgentId, prevAgentEmail, prevAgentName,
                targetAgent.getUserId(), targetAgent.getEmail(), targetAgent.getDisplayName(),
                queueId, queueId, prevTeamId, targetTeamId, opType, actorUserId, actorEmail, reason, null);

        log.info("Ticket {} {} to agent {} ({}) by actor {}",
                ticketReference, opType, targetAgent.getDisplayName(), targetAgent.getUserId(), actorEmail);

        return getCurrentAssignment(ticketReference);
    }

    @Override
    public synchronized CurrentAssignmentDto unassignTicket(String ticketReference, UnassignTicketRequest request, Long actorUserId, String actorEmail) {
        TicketDto ticket = resolveTicket(ticketReference);

        // Optimistic Concurrency Check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(ticket.getVersion())) {
            throw new IllegalStateException("Ticket version conflict: expected " + request.getExpectedVersion() + " but was " + ticket.getVersion());
        }

        if (ticket.getAssignedAgentId() == null) {
            // Already unassigned - idempotent
            return getCurrentAssignment(ticketReference);
        }

        Long prevAgentId = ticket.getAssignedAgentId();
        String prevAgentEmail = ticket.getAssignedAgentEmail();
        String prevAgentName = ticket.getAssignedAgentName();
        String queueId = ticket.getAssignedQueueId();
        String prevTeamId = ticket.getAssignedTeamId();

        ticket.setAssignedAgentId(null);
        ticket.setAssignedAgentEmail(null);
        ticket.setAssignedAgentName(null);
        ticket.setAssignedAt(null);
        ticket.setVersion(ticket.getVersion() + 1);
        ticket.setUpdatedAt(Instant.now());

        String reason = request.getReason() != null ? request.getReason().trim() : "Unassigned by authorized personnel";

        recordOwnershipEvent(ticket, prevAgentId, prevAgentEmail, prevAgentName,
                null, null, null,
                queueId, queueId, prevTeamId, prevTeamId, "UNASSIGN", actorUserId, actorEmail, reason, null);

        log.info("Ticket {} unassigned by actor {}", ticketReference, actorEmail);

        return getCurrentAssignment(ticketReference);
    }

    @Override
    public synchronized CurrentAssignmentDto transferTicket(String ticketReference, TransferTicketRequest request, Long actorUserId, String actorEmail) {
        TicketDto ticket = resolveTicket(ticketReference);

        // Optimistic Concurrency Check
        if (request.getExpectedVersion() != null && !request.getExpectedVersion().equals(ticket.getVersion())) {
            throw new IllegalStateException("Ticket version conflict: expected " + request.getExpectedVersion() + " but was " + ticket.getVersion());
        }

        if (request.getReason() == null || request.getReason().trim().length() < 3) {
            throw new BadRequestException("A valid transfer reason (minimum 3 characters) is required.");
        }

        EligibleAgentDto targetAgent = resolveEligibleAgent(request.getTargetAgentId());

        String sourceQueueId = ticket.getAssignedQueueId();
        String targetQueueId = (request.getTargetQueueId() != null && !request.getTargetQueueId().isBlank())
                ? request.getTargetQueueId().trim()
                : sourceQueueId;

        boolean isCrossQueue = targetQueueId != null && !targetQueueId.equalsIgnoreCase(sourceQueueId);

        // If target queue specified, verify queue exists and is enabled
        if (targetQueueId != null) {
            SupportQueueDto targetQueue = supportQueueService.getQueueById(targetQueueId)
                    .orElseThrow(() -> new ResourceNotFoundException("SupportQueue", "queueId", targetQueueId));
            if (!targetQueue.isEnabled()) {
                throw new IllegalStateException("Destination queue '" + targetQueueId + "' is disabled");
            }

            // Tenant boundary check on target queue
            if ("COMPANY".equalsIgnoreCase(targetQueue.getScopeType())
                    && targetQueue.getCompanyId() != null
                    && !targetQueue.getCompanyId().equalsIgnoreCase(ticket.getCompanyId())) {
                throw new AccessDeniedException("Destination queue belongs to company '" + targetQueue.getCompanyId()
                        + "' which does not match ticket company '" + ticket.getCompanyId() + "'");
            }
        }

        // Validate Team Scope if destination team specified
        String sourceTeamId = ticket.getAssignedTeamId();
        String targetTeamId = (request.getTargetTeamId() != null && !request.getTargetTeamId().isBlank())
                ? request.getTargetTeamId().trim()
                : sourceTeamId;

        boolean isCrossTeam = targetTeamId != null && !targetTeamId.equalsIgnoreCase(sourceTeamId);

        if (targetTeamId != null && supportTeamService != null) {
            SupportTeamDto targetTeam = supportTeamService.getTeamById(targetTeamId)
                    .orElseThrow(() -> new ResourceNotFoundException("SupportTeam", "teamId", targetTeamId));
            if (!"ACTIVE".equalsIgnoreCase(targetTeam.getStatus())) {
                throw new IllegalStateException("Destination team '" + targetTeamId + "' is inactive or archived");
            }

            // Tenant boundary check on target team
            if ("COMPANY".equalsIgnoreCase(targetTeam.getScopeType())
                    && targetTeam.getScopeId() != null
                    && ticket.getCompanyId() != null
                    && !targetTeam.getScopeId().equalsIgnoreCase(ticket.getCompanyId())) {
                throw new AccessDeniedException("Destination team belongs to company '" + targetTeam.getScopeId()
                        + "' which does not match ticket company '" + ticket.getCompanyId() + "'");
            }

            // Target agent must be an active member of destination team
            if (!supportTeamService.isUserMemberOfTeam(targetAgent.getUserId(), targetTeamId)) {
                throw new AccessDeniedException("Agent '" + targetAgent.getDisplayName()
                        + "' is not an active member of destination team '" + targetTeam.getName() + "'");
            }
        }

        // Target agent must be eligible for target queue
        validateAgentQueueEligibility(targetAgent, targetQueueId);

        // Tenant scope check on target agent
        validateTenantScope(targetAgent, ticket);

        Long prevAgentId = ticket.getAssignedAgentId();
        String prevAgentEmail = ticket.getAssignedAgentEmail();
        String prevAgentName = ticket.getAssignedAgentName();

        // Update queue in ticket & queue service if cross-queue
        if (isCrossQueue) {
            ticket.setAssignedQueueId(targetQueueId);
            supportQueueService.getQueueById(targetQueueId).ifPresent(q -> ticket.setAssignedQueueName(q.getName()));
            if (sourceQueueId != null) {
                supportQueueService.recordTicketCountDelta(sourceQueueId, -1);
            }
            supportQueueService.recordTicketCountDelta(targetQueueId, 1);
        }

        // Update team in ticket if specified
        if (targetTeamId != null) {
            ticket.setAssignedTeamId(targetTeamId);
            if (supportTeamService != null) {
                supportTeamService.getTeamById(targetTeamId).ifPresent(t -> ticket.setAssignedTeamName(t.getName()));
            }
        }

        // Update assignee
        ticket.setAssignedAgentId(targetAgent.getUserId());
        ticket.setAssignedAgentEmail(targetAgent.getEmail());
        ticket.setAssignedAgentName(targetAgent.getDisplayName());
        ticket.setAssignedAt(Instant.now());
        ticket.setVersion(ticket.getVersion() + 1);
        ticket.setUpdatedAt(Instant.now());

        String opType;
        if (isCrossQueue) {
            opType = "TRANSFER_CROSS_QUEUE";
        } else if (isCrossTeam) {
            opType = "TRANSFER_TEAM";
        } else {
            opType = "TRANSFER_SAME_QUEUE";
        }

        recordOwnershipEvent(ticket, prevAgentId, prevAgentEmail, prevAgentName,
                targetAgent.getUserId(), targetAgent.getEmail(), targetAgent.getDisplayName(),
                sourceQueueId, targetQueueId, sourceTeamId, targetTeamId, opType, actorUserId, actorEmail,
                request.getReason().trim(), request.getHandoffNotes());

        log.info("Ticket {} transferred ({}) from agent {} to {} (queue: {} -> {}, team: {} -> {}) by {}",
                ticketReference, opType, prevAgentId, targetAgent.getUserId(), sourceQueueId, targetQueueId, sourceTeamId, targetTeamId, actorEmail);

        return getCurrentAssignment(ticketReference);
    }

    @Override
    public List<TicketOwnershipRecordDto> getOwnershipHistory(String ticketReference) {
        if (ticketReference == null) return Collections.emptyList();
        return ownershipHistoryByTicket.getOrDefault(ticketReference.trim().toUpperCase(), Collections.emptyList());
    }

    @Override
    public List<EligibleAgentDto> getEligibleAgents(String queueId, String companyScope) {
        return eligibleAgentsById.values().stream()
                .filter(EligibleAgentDto::isActive)
                .filter(a -> {
                    // Check queue membership if queueId specified
                    if (queueId != null && !queueId.isBlank() && !"ALL".equalsIgnoreCase(queueId)) {
                        boolean inCatalogQueue = a.getAssignedQueues() != null && a.getAssignedQueues().contains(queueId);
                        boolean inServiceQueue = supportQueueService.isUserMemberOfQueue(queueId, a.getUserId());
                        if (!inCatalogQueue && !inServiceQueue) {
                            return false;
                        }
                    }
                    // Check company scope isolation
                    if (companyScope != null && !companyScope.isBlank() && !"GLOBAL".equalsIgnoreCase(companyScope)) {
                        if (!"GLOBAL".equalsIgnoreCase(a.getCompanyScope()) && !companyScope.equalsIgnoreCase(a.getCompanyScope())) {
                            return false;
                        }
                    }
                    return true;
                })
                .sorted(Comparator.comparing(EligibleAgentDto::getDisplayName))
                .collect(Collectors.toList());
    }

    private TicketDto resolveTicket(String ticketReference) {
        if (ticketReference == null || ticketReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        return supportTicketService.findTicketByReference(ticketReference.trim().toUpperCase())
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "publicReference", ticketReference));
    }

    private EligibleAgentDto resolveEligibleAgent(Long agentUserId) {
        if (agentUserId == null) {
            throw new BadRequestException("Agent user ID is required");
        }
        EligibleAgentDto agent = eligibleAgentsById.get(agentUserId);
        if (agent == null) {
            throw new ResourceNotFoundException("SupportAgent", "userId", agentUserId);
        }
        if (!agent.isActive()) {
            throw new IllegalStateException("Support agent '" + agent.getDisplayName() + "' is inactive and cannot be assigned");
        }
        return agent;
    }

    private void validateAgentQueueEligibility(EligibleAgentDto agent, String queueId) {
        if (queueId == null || queueId.isBlank()) {
            return; // Unqueued tickets can be assigned freely to support personnel
        }

        boolean inCatalogQueue = agent.getAssignedQueues() != null && agent.getAssignedQueues().contains(queueId);
        boolean inServiceQueue = supportQueueService.isUserMemberOfQueue(queueId, agent.getUserId());

        if (!inCatalogQueue && !inServiceQueue) {
            throw new AccessDeniedException("Agent '" + agent.getDisplayName() + "' is not an authorized member of queue '" + queueId + "'");
        }
    }

    private void validateTenantScope(EligibleAgentDto agent, TicketDto ticket) {
        if ("GLOBAL".equalsIgnoreCase(agent.getCompanyScope())) {
            return; // Global support staff can work across all company tickets
        }
        if (ticket.getCompanyId() != null && !agent.getCompanyScope().equalsIgnoreCase(ticket.getCompanyId())) {
            throw new AccessDeniedException("Agent belongs to company scope '" + agent.getCompanyScope()
                    + "' and cannot handle ticket for company '" + ticket.getCompanyId() + "'");
        }
    }

    private void recordOwnershipEvent(TicketDto ticket,
                                      Long prevAgentId, String prevAgentEmail, String prevAgentName,
                                      Long newAgentId, String newAgentEmail, String newAgentName,
                                      String prevQueueId, String newQueueId,
                                      String prevTeamId, String newTeamId,
                                      String opType, Long actorUserId, String actorEmail,
                                      String reason, String handoffNotes) {

        TicketOwnershipRecordDto record = new TicketOwnershipRecordDto(
                "OWN-" + UUID.randomUUID().toString().substring(0, 8),
                ticket.getId(),
                ticket.getPublicReference(),
                prevAgentId,
                prevAgentEmail,
                prevAgentName,
                newAgentId,
                newAgentEmail,
                newAgentName,
                prevQueueId,
                newQueueId,
                prevTeamId,
                newTeamId,
                opType,
                actorUserId,
                actorEmail,
                reason,
                handoffNotes,
                Instant.now()
        );

        ownershipHistoryByTicket.computeIfAbsent(ticket.getPublicReference(), k -> new CopyOnWriteArrayList<>())
                .add(record);

        // Record in auditable ticket history
        try {
            String summary = String.format("Ownership %s: %s -> %s",
                    opType,
                    prevAgentName != null ? prevAgentName : "Unassigned",
                    newAgentName != null ? newAgentName : "Unassigned");

            ticketHistoryService.recordFieldChange(
                    ticket.getId(),
                    ticket.getPublicReference(),
                    "OWNERSHIP_" + opType,
                    summary,
                    "assignedAgentId",
                    prevAgentId != null ? String.valueOf(prevAgentId) : null,
                    newAgentId != null ? String.valueOf(newAgentId) : null,
                    reason,
                    "INTERNAL_ONLY",
                    actorUserId,
                    actorEmail,
                    actorEmail,
                    "SUPPORT_AGENT"
            );
        } catch (Exception e) {
            log.warn("Failed to record ownership change to TicketHistoryService: {}", e.getMessage());
        }
    }
}

