package com.hyrrapp.modules.support.selfservice.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.selfservice.dto.*;
import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingFlowEntity;
import com.hyrrapp.modules.support.selfservice.entity.SupportTroubleshootingSessionEntity;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingFlowRepository;
import com.hyrrapp.modules.support.selfservice.repository.SupportTroubleshootingSessionRepository;
import com.hyrrapp.modules.support.selfservice.service.TroubleshootingService;
import com.hyrrapp.modules.support.ticket.dto.CreateTicketRequest;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class TroubleshootingServiceImpl implements TroubleshootingService {

    private final SupportTroubleshootingFlowRepository flowRepository;
    private final SupportTroubleshootingSessionRepository sessionRepository;
    private final SupportKnowledgeArticleRepository articleRepository;
    private final SupportTicketService ticketService;
    private final ObjectMapper objectMapper;

    private static final Set<String> ALLOWED_NODE_TYPES = Set.of(
            "QUESTION", "ACTION_GUIDANCE", "ARTICLE_REFERENCE",
            "RESOLUTION_CHECK", "RESOLVED", "ESCALATION", "INFORMATION"
    );

    // =========================================================================
    // 1. USER TROUBLESHOOTING JOURNEY & DISCOVERY
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public List<TroubleshootingFlowDto> getEligibleFlows(String context, String issueType, UserPrincipal user) {
        String cleanContext = (context != null && !context.isBlank()) ? context.trim().toUpperCase() : null;
        String cleanIssue = (issueType != null && !issueType.isBlank()) ? issueType.trim().toUpperCase() : null;

        List<SupportTroubleshootingFlowEntity> entities = flowRepository.findEligiblePublishedFlows(cleanContext, cleanIssue);
        Set<String> userRoles = resolveAllUserRoles(user);

        return entities.stream()
                .filter(f -> isFlowAccessibleForUser(f, userRoles))
                .map(this::mapFlowToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingFlowDto getFlowDetail(String flowId, UserPrincipal user) {
        SupportTroubleshootingFlowEntity entity = flowRepository.findByFlowId(flowId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId));

        if (!"PUBLISHED".equalsIgnoreCase(entity.getLifecycleState()) && !isSupportStaffOrAdmin(user)) {
            throw new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId);
        }

        return mapFlowToDto(entity);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto startSession(StartTroubleshootingSessionRequest request, UserPrincipal user, String clientIp) {
        if (request.getFlowId() == null || request.getFlowId().isBlank()) {
            throw new BadRequestException("Flow ID is required to start a troubleshooting session");
        }

        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(request.getFlowId())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", request.getFlowId()));

        if (!"PUBLISHED".equalsIgnoreCase(flow.getLifecycleState()) && !isSupportStaffOrAdmin(user)) {
            throw new BadRequestException("Flow " + request.getFlowId() + " is not published");
        }

        String sessionId = "SESS-TS-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();
        LocalDateTime now = LocalDateTime.now();

        List<TroubleshootingNodeDto> nodes = deserializeNodes(flow.getNodesJson());
        TroubleshootingNodeDto entryNode = findNodeById(nodes, flow.getEntryNodeId());
        if (entryNode == null) {
            throw new BadRequestException("Flow configuration error: entry node " + flow.getEntryNodeId() + " does not exist");
        }

        List<Map<String, Object>> initialHistory = new ArrayList<>();
        Map<String, Object> initialStep = new HashMap<>();
        initialStep.put("stepIndex", 0);
        initialStep.put("nodeId", entryNode.getNodeId());
        initialStep.put("title", entryNode.getTitle());
        initialStep.put("nodeType", entryNode.getNodeType());
        initialStep.put("timestamp", now.toString());
        initialHistory.add(initialStep);

        SupportTroubleshootingSessionEntity session = SupportTroubleshootingSessionEntity.builder()
                .sessionId(sessionId)
                .flowId(flow.getFlowId())
                .flowVersion(flow.getFlowVersion())
                .userId(user != null ? user.getId() : null)
                .userEmail(user != null ? user.getEmail() : null)
                .companyId(request.getCompanyId())
                .currentNodeId(entryNode.getNodeId())
                .sessionStatus("ACTIVE")
                .stepsCompleted(0)
                .historyJson(serializeHistory(initialHistory))
                .startedAt(now)
                .lastActivityAt(now)
                .build();

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        log.info("Started troubleshooting session {} for flow {} by user {}", sessionId, flow.getFlowId(), user != null ? user.getEmail() : "anonymous");
        return mapSessionToDto(saved, flow, entryNode);
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingSessionDto getSession(String sessionId, UserPrincipal user) {
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, user);

        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(session.getFlowId())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", session.getFlowId()));

        List<TroubleshootingNodeDto> nodes = deserializeNodes(flow.getNodesJson());
        TroubleshootingNodeDto currentNode = findNodeById(nodes, session.getCurrentNodeId());

        return mapSessionToDto(session, flow, currentNode);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto submitAnswer(String sessionId, SubmitSessionAnswerRequest request, UserPrincipal user) {
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, user);

        if (!"ACTIVE".equalsIgnoreCase(session.getSessionStatus())) {
            throw new BadRequestException("Session is not active (current status: " + session.getSessionStatus() + ")");
        }

        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(session.getFlowId())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", session.getFlowId()));

        List<TroubleshootingNodeDto> nodes = deserializeNodes(flow.getNodesJson());
        TroubleshootingNodeDto currentNode = findNodeById(nodes, session.getCurrentNodeId());
        if (currentNode == null) {
            throw new BadRequestException("Session corrupted: current node " + session.getCurrentNodeId() + " not found in flow");
        }

        if (currentNode.isTerminal()) {
            throw new BadRequestException("Current node " + currentNode.getNodeId() + " is already terminal");
        }

        // Validate selected option against current node's options
        TroubleshootingOptionDto selectedOption = null;
        for (TroubleshootingOptionDto opt : currentNode.getOptions()) {
            if (opt.getOptionKey().equalsIgnoreCase(request.getOptionKey())) {
                selectedOption = opt;
                break;
            }
        }

        if (selectedOption == null) {
            throw new BadRequestException("Invalid option key '" + request.getOptionKey() + "' for step " + currentNode.getNodeId());
        }

        String nextNodeId = selectedOption.getTargetNodeId();
        TroubleshootingNodeDto nextNode = findNodeById(nodes, nextNodeId);
        if (nextNode == null) {
            throw new BadRequestException("Transition error: target node " + nextNodeId + " does not exist");
        }

        LocalDateTime now = LocalDateTime.now();
        List<Map<String, Object>> history = deserializeHistory(session.getHistoryJson());

        Map<String, Object> historyEntry = new HashMap<>();
        historyEntry.put("stepIndex", session.getStepsCompleted() + 1);
        historyEntry.put("nodeId", currentNode.getNodeId());
        historyEntry.put("selectedOptionKey", selectedOption.getOptionKey());
        historyEntry.put("selectedOptionLabel", selectedOption.getLabel());
        historyEntry.put("notes", request.getNotes());
        historyEntry.put("timestamp", now.toString());
        history.add(historyEntry);

        session.setCurrentNodeId(nextNodeId);
        session.setStepsCompleted(session.getStepsCompleted() + 1);
        session.setHistoryJson(serializeHistory(history));
        session.setLastActivityAt(now);

        // Check if next node is terminal
        if (nextNode.isTerminal() || "RESOLVED".equalsIgnoreCase(nextNode.getNodeType()) || "ESCALATION".equalsIgnoreCase(nextNode.getNodeType())) {
            if ("RESOLVED".equalsIgnoreCase(nextNode.getNodeType()) || "RESOLVED".equalsIgnoreCase(nextNode.getTerminalOutcome())) {
                session.setSessionStatus("COMPLETED");
                session.setFinalOutcome("RESOLVED");
                session.setCompletedAt(now);
            } else if ("ESCALATION".equalsIgnoreCase(nextNode.getNodeType()) || "ESCALATED".equalsIgnoreCase(nextNode.getTerminalOutcome())) {
                session.setSessionStatus("ESCALATED");
                session.setFinalOutcome("ESCALATED");
                session.setCompletedAt(now);
            } else if (nextNode.getTerminalOutcome() != null) {
                session.setSessionStatus("COMPLETED");
                session.setFinalOutcome(nextNode.getTerminalOutcome());
                session.setCompletedAt(now);
            }
        }

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        log.info("Session {} transitioned from node {} to {} (status: {})", sessionId, currentNode.getNodeId(), nextNodeId, saved.getSessionStatus());
        return mapSessionToDto(saved, flow, nextNode);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto resumeSession(String sessionId, UserPrincipal user) {
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, user);

        session.setLastActivityAt(LocalDateTime.now());
        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);

        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(session.getFlowId())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", session.getFlowId()));

        List<TroubleshootingNodeDto> nodes = deserializeNodes(flow.getNodesJson());
        TroubleshootingNodeDto currentNode = findNodeById(nodes, session.getCurrentNodeId());

        return mapSessionToDto(saved, flow, currentNode);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto completeSession(String sessionId, UserPrincipal user) {
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, user);

        if (!"ACTIVE".equalsIgnoreCase(session.getSessionStatus())) {
            return getSession(sessionId, user);
        }

        session.setSessionStatus("COMPLETED");
        if (session.getFinalOutcome() == null) {
            session.setFinalOutcome("NOT_RESOLVED");
        }
        session.setCompletedAt(LocalDateTime.now());
        session.setLastActivityAt(LocalDateTime.now());

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        return getSession(saved.getSessionId(), user);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto recordResolution(String sessionId, RecordResolutionRequest request, UserPrincipal user) {
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, user);

        LocalDateTime now = LocalDateTime.now();
        if (Boolean.TRUE.equals(request.getResolved())) {
            session.setFinalOutcome("RESOLVED");
            session.setSessionStatus("COMPLETED");
            session.setCompletedAt(now);
        } else {
            session.setFinalOutcome("NOT_RESOLVED");
        }
        session.setLastActivityAt(now);

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        return getSession(saved.getSessionId(), user);
    }

    @Override
    @Transactional
    public TroubleshootingSessionDto escalateToSupport(String sessionId, EscalateSessionRequest request, UserPrincipal user, String clientIp) {
        SupportTroubleshootingSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingSession", "sessionId", sessionId));

        verifySessionOwnership(session, user);

        // Idempotency guard: If already escalated with a ticket reference, return immediately
        if (session.getTicketReference() != null && !session.getTicketReference().isBlank()) {
            log.info("Idempotent escalation check: Session {} already escalated to ticket {}", sessionId, session.getTicketReference());
            return getSession(sessionId, user);
        }

        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(session.getFlowId())
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", session.getFlowId()));

        // Prepare ticket creation payload
        String subject = (request != null && request.getSubject() != null && !request.getSubject().isBlank())
                ? request.getSubject()
                : "Escalation from Troubleshooting: " + flow.getTitle();

        StringBuilder descriptionBuilder = new StringBuilder();
        descriptionBuilder.append("User requested escalation following guided self-service troubleshooting.\n\n");
        descriptionBuilder.append("Troubleshooting Flow: ").append(flow.getTitle()).append(" (ID: ").append(flow.getFlowId()).append(")\n");
        descriptionBuilder.append("Context: ").append(flow.getApplicableContext()).append(" | Issue: ").append(flow.getIssueType()).append("\n");
        descriptionBuilder.append("Session ID: ").append(session.getSessionId()).append("\n");
        descriptionBuilder.append("Steps Completed: ").append(session.getStepsCompleted()).append("\n\n");

        List<Map<String, Object>> history = deserializeHistory(session.getHistoryJson());
        descriptionBuilder.append("Troubleshooting History:\n");
        for (Map<String, Object> h : history) {
            descriptionBuilder.append("- Step ").append(h.get("stepIndex"))
                    .append(" (").append(h.get("nodeId")).append("): ")
                    .append(h.get("selectedOptionLabel") != null ? h.get("selectedOptionLabel") : "Visited")
                    .append("\n");
        }

        if (request != null && request.getCustomNotes() != null && !request.getCustomNotes().isBlank()) {
            descriptionBuilder.append("\nUser Notes:\n").append(request.getCustomNotes()).append("\n");
        }

        CreateTicketRequest ticketReq = CreateTicketRequest.builder()
                .subject(subject)
                .description(descriptionBuilder.toString())
                .companyId(session.getCompanyId())
                .channel("WEB_PORTAL")
                .priority((request != null && request.getUrgency() != null) ? request.getUrgency() : "NORMAL")
                .build();

        Long requesterUserId = user != null ? user.getId() : (session.getUserId() != null ? session.getUserId() : 1L);
        String requesterEmail = user != null ? user.getEmail() : (session.getUserEmail() != null ? session.getUserEmail() : "guest@hirrapp.com");
        String requesterName = user != null ? (user.getFirstName() + " " + user.getLastName()) : "Troubleshooting User";

        TicketDto createdTicket = ticketService.createTicket(ticketReq, requesterUserId, requesterEmail, requesterName, clientIp);

        LocalDateTime now = LocalDateTime.now();
        session.setTicketReference(createdTicket.getPublicReference());
        session.setSessionStatus("ESCALATED");
        session.setFinalOutcome("ESCALATED");
        session.setCompletedAt(now);
        session.setLastActivityAt(now);

        SupportTroubleshootingSessionEntity saved = sessionRepository.save(session);
        log.info("Session {} escalated successfully to ticket {}", sessionId, createdTicket.getPublicReference());
        return getSession(saved.getSessionId(), user);
    }

    // =========================================================================
    // 2. FLOW ADMINISTRATION & LIFECYCLE GOVERNANCE
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public Page<TroubleshootingFlowDto> listAdminFlows(String query, String lifecycleState, String context, Pageable pageable) {
        String cleanQuery = (query != null && !query.isBlank()) ? query.trim() : null;
        String cleanState = (lifecycleState != null && !lifecycleState.isBlank()) ? lifecycleState.trim().toUpperCase() : null;
        String cleanContext = (context != null && !context.isBlank()) ? context.trim().toUpperCase() : null;

        return flowRepository.searchAdminFlows(cleanQuery, cleanState, cleanContext, pageable)
                .map(this::mapFlowToDto);
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingFlowDto getAdminFlow(String flowId) {
        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(flowId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId));
        return mapFlowToDto(flow);
    }

    @Override
    @Transactional
    public TroubleshootingFlowDto createFlow(CreateTroubleshootingFlowRequest request, String actorName) {
        if (flowRepository.existsByFlowId(request.getFlowId())) {
            throw new BadRequestException("Flow with ID '" + request.getFlowId() + "' already exists");
        }

        TroubleshootingFlowDto candidate = TroubleshootingFlowDto.builder()
                .flowId(request.getFlowId())
                .title(request.getTitle())
                .description(request.getDescription())
                .issueType(request.getIssueType().trim().toUpperCase())
                .applicableContext(request.getApplicableContext().trim().toUpperCase())
                .targetRole(request.getTargetRole() != null ? request.getTargetRole().trim().toUpperCase() : "ALL")
                .entryNodeId(request.getEntryNodeId())
                .nodes(request.getNodes())
                .build();

        TroubleshootingValidationResultDto val = validateFlowDefinition(candidate);
        if (!val.isValid()) {
            throw new BadRequestException("Flow validation failed: " + String.join("; ", val.getErrors()));
        }

        SupportTroubleshootingFlowEntity entity = SupportTroubleshootingFlowEntity.builder()
                .flowId(request.getFlowId().trim())
                .title(request.getTitle().trim())
                .description(request.getDescription())
                .issueType(request.getIssueType().trim().toUpperCase())
                .applicableContext(request.getApplicableContext().trim().toUpperCase())
                .targetRole(request.getTargetRole() != null && !request.getTargetRole().isBlank() ? request.getTargetRole().trim().toUpperCase() : "ALL")
                .lifecycleState("DRAFT")
                .entryNodeId(request.getEntryNodeId().trim())
                .nodesJson(serializeNodes(request.getNodes()))
                .flowVersion(1)
                .createdBy(actorName != null ? actorName : "SYSTEM")
                .updatedBy(actorName != null ? actorName : "SYSTEM")
                .build();

        SupportTroubleshootingFlowEntity saved = flowRepository.save(entity);
        log.info("Created troubleshooting flow {} by {}", saved.getFlowId(), actorName);
        return mapFlowToDto(saved);
    }

    @Override
    @Transactional
    public TroubleshootingFlowDto updateFlow(String flowId, UpdateTroubleshootingFlowRequest request, String actorName) {
        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(flowId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId));

        if ("ARCHIVED".equalsIgnoreCase(flow.getLifecycleState())) {
            throw new BadRequestException("Cannot update an archived troubleshooting flow");
        }

        if (request.getTitle() != null && !request.getTitle().isBlank()) {
            flow.setTitle(request.getTitle().trim());
        }
        if (request.getDescription() != null) {
            flow.setDescription(request.getDescription());
        }
        if (request.getIssueType() != null && !request.getIssueType().isBlank()) {
            flow.setIssueType(request.getIssueType().trim().toUpperCase());
        }
        if (request.getApplicableContext() != null && !request.getApplicableContext().isBlank()) {
            flow.setApplicableContext(request.getApplicableContext().trim().toUpperCase());
        }
        if (request.getTargetRole() != null && !request.getTargetRole().isBlank()) {
            flow.setTargetRole(request.getTargetRole().trim().toUpperCase());
        }
        if (request.getEntryNodeId() != null && !request.getEntryNodeId().isBlank()) {
            flow.setEntryNodeId(request.getEntryNodeId().trim());
        }
        if (request.getNodes() != null && !request.getNodes().isEmpty()) {
            TroubleshootingFlowDto candidate = mapFlowToDto(flow);
            candidate.setNodes(request.getNodes());
            TroubleshootingValidationResultDto val = validateFlowDefinition(candidate);
            if (!val.isValid()) {
                throw new BadRequestException("Updated flow validation failed: " + String.join("; ", val.getErrors()));
            }
            flow.setNodesJson(serializeNodes(request.getNodes()));
            flow.setFlowVersion(flow.getFlowVersion() + 1);
        }

        flow.setUpdatedBy(actorName != null ? actorName : "SYSTEM");
        SupportTroubleshootingFlowEntity saved = flowRepository.save(flow);
        log.info("Updated troubleshooting flow {} by {}", saved.getFlowId(), actorName);
        return mapFlowToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public TroubleshootingValidationResultDto validateFlow(String flowId) {
        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(flowId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId));
        return validateFlowDefinition(mapFlowToDto(flow));
    }

    @Override
    public TroubleshootingValidationResultDto validateFlowDefinition(TroubleshootingFlowDto flow) {
        List<String> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();

        if (flow.getFlowId() == null || flow.getFlowId().isBlank()) {
            errors.add("Flow ID is required");
        }
        if (flow.getTitle() == null || flow.getTitle().isBlank()) {
            errors.add("Title is required");
        }
        if (flow.getEntryNodeId() == null || flow.getEntryNodeId().isBlank()) {
            errors.add("Entry node ID is required");
        }

        List<TroubleshootingNodeDto> nodes = flow.getNodes() != null ? flow.getNodes() : Collections.emptyList();
        if (nodes.isEmpty()) {
            errors.add("Flow must contain at least one node");
            return TroubleshootingValidationResultDto.builder()
                    .valid(false)
                    .errors(errors)
                    .warnings(warnings)
                    .totalNodes(0)
                    .terminalNodes(0)
                    .build();
        }

        Map<String, TroubleshootingNodeDto> nodeMap = new HashMap<>();
        int terminalCount = 0;

        for (TroubleshootingNodeDto n : nodes) {
            if (n.getNodeId() == null || n.getNodeId().isBlank()) {
                errors.add("All nodes must have a valid non-empty nodeId");
                continue;
            }
            if (nodeMap.containsKey(n.getNodeId())) {
                errors.add("Duplicate nodeId detected: '" + n.getNodeId() + "'");
            }
            nodeMap.put(n.getNodeId(), n);

            if (n.getNodeType() == null || !ALLOWED_NODE_TYPES.contains(n.getNodeType().toUpperCase())) {
                errors.add("Node '" + n.getNodeId() + "' has invalid nodeType: '" + n.getNodeType() + "'");
            }

            if (n.isTerminal() || "RESOLVED".equalsIgnoreCase(n.getNodeType()) || "ESCALATION".equalsIgnoreCase(n.getNodeType())) {
                terminalCount++;
            }

            // Question nodes must have diagnostic question and options
            if ("QUESTION".equalsIgnoreCase(n.getNodeType()) || "RESOLUTION_CHECK".equalsIgnoreCase(n.getNodeType())) {
                if (n.getDiagnosticQuestion() == null || n.getDiagnosticQuestion().isBlank()) {
                    errors.add("Question node '" + n.getNodeId() + "' requires diagnosticQuestion text");
                }
                if (n.getOptions() == null || n.getOptions().isEmpty()) {
                    errors.add("Question node '" + n.getNodeId() + "' must have at least one answer option");
                }
            }

            // Check options uniqueness and target references
            if (n.getOptions() != null) {
                Set<String> optionKeys = new HashSet<>();
                for (TroubleshootingOptionDto opt : n.getOptions()) {
                    if (opt.getOptionKey() == null || opt.getOptionKey().isBlank()) {
                        errors.add("Node '" + n.getNodeId() + "' contains an option with blank optionKey");
                    } else if (optionKeys.contains(opt.getOptionKey())) {
                        errors.add("Node '" + n.getNodeId() + "' contains duplicate optionKey: '" + opt.getOptionKey() + "'");
                    } else {
                        optionKeys.add(opt.getOptionKey());
                    }

                    if (opt.getTargetNodeId() == null || opt.getTargetNodeId().isBlank()) {
                        errors.add("Option '" + opt.getOptionKey() + "' in node '" + n.getNodeId() + "' missing targetNodeId");
                    }
                }
            }

            // Article reference check
            if ("ARTICLE_REFERENCE".equalsIgnoreCase(n.getNodeType()) && n.getArticleId() != null && !n.getArticleId().isBlank()) {
                Optional<SupportKnowledgeArticleEntity> artOpt = articleRepository.findByArticleId(n.getArticleId());
                if (artOpt.isEmpty()) {
                    errors.add("Node '" + n.getNodeId() + "' references non-existent article: '" + n.getArticleId() + "'");
                } else if (!"PUBLISHED".equalsIgnoreCase(artOpt.get().getLifecycleState())) {
                    warnings.add("Node '" + n.getNodeId() + "' references unpublished article: '" + n.getArticleId() + "'");
                }
            }
        }

        // Verify entry node exists
        if (flow.getEntryNodeId() != null && !nodeMap.containsKey(flow.getEntryNodeId())) {
            errors.add("Configured entry node '" + flow.getEntryNodeId() + "' does not exist in flow nodes");
        }

        // Verify all targetNodeIds exist
        for (TroubleshootingNodeDto n : nodes) {
            if (n.getOptions() != null) {
                for (TroubleshootingOptionDto opt : n.getOptions()) {
                    if (opt.getTargetNodeId() != null && !nodeMap.containsKey(opt.getTargetNodeId())) {
                        errors.add("Option '" + opt.getOptionKey() + "' in node '" + n.getNodeId() + "' targets non-existent node: '" + opt.getTargetNodeId() + "'");
                    }
                }
            }
        }

        // Cycle and Infinite Loop Detection via DFS
        if (flow.getEntryNodeId() != null && nodeMap.containsKey(flow.getEntryNodeId())) {
            Set<String> visited = new HashSet<>();
            Set<String> recursionStack = new HashSet<>();
            if (hasCycleDFS(flow.getEntryNodeId(), nodeMap, visited, recursionStack)) {
                errors.add("Unintended infinite cycle detected in flow branching paths");
            }
        }

        if (terminalCount == 0) {
            errors.add("Flow must contain at least one terminal outcome node (e.g. RESOLVED or ESCALATION)");
        }

        return TroubleshootingValidationResultDto.builder()
                .valid(errors.isEmpty())
                .errors(errors)
                .warnings(warnings)
                .totalNodes(nodes.size())
                .terminalNodes(terminalCount)
                .build();
    }

    private boolean hasCycleDFS(String current, Map<String, TroubleshootingNodeDto> nodeMap, Set<String> visited, Set<String> recursionStack) {
        if (recursionStack.contains(current)) {
            return true;
        }
        if (visited.contains(current)) {
            return false;
        }

        visited.add(current);
        recursionStack.add(current);

        TroubleshootingNodeDto node = nodeMap.get(current);
        if (node != null && node.getOptions() != null) {
            for (TroubleshootingOptionDto opt : node.getOptions()) {
                if (opt.getTargetNodeId() != null && nodeMap.containsKey(opt.getTargetNodeId())) {
                    if (hasCycleDFS(opt.getTargetNodeId(), nodeMap, visited, recursionStack)) {
                        return true;
                    }
                }
            }
        }

        recursionStack.remove(current);
        return false;
    }

    @Override
    @Transactional
    public TroubleshootingFlowDto publishFlow(String flowId, String actorName) {
        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(flowId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId));

        TroubleshootingValidationResultDto val = validateFlowDefinition(mapFlowToDto(flow));
        if (!val.isValid()) {
            throw new BadRequestException("Cannot publish invalid flow: " + String.join("; ", val.getErrors()));
        }

        flow.setLifecycleState("PUBLISHED");
        flow.setUpdatedBy(actorName != null ? actorName : "SYSTEM");
        SupportTroubleshootingFlowEntity saved = flowRepository.save(flow);
        log.info("Published troubleshooting flow {} by {}", saved.getFlowId(), actorName);
        return mapFlowToDto(saved);
    }

    @Override
    @Transactional
    public TroubleshootingFlowDto archiveFlow(String flowId, String actorName) {
        SupportTroubleshootingFlowEntity flow = flowRepository.findByFlowId(flowId)
                .orElseThrow(() -> new ResourceNotFoundException("TroubleshootingFlow", "flowId", flowId));

        flow.setLifecycleState("ARCHIVED");
        flow.setUpdatedBy(actorName != null ? actorName : "SYSTEM");
        SupportTroubleshootingFlowEntity saved = flowRepository.save(flow);
        log.info("Archived troubleshooting flow {} by {}", saved.getFlowId(), actorName);
        return mapFlowToDto(saved);
    }

    // =========================================================================
    // 3. OPERATIONAL DEFLECTION METRICS
    // =========================================================================

    @Override
    @Transactional(readOnly = true)
    public SupportDeflectionMetricsDto getDeflectionMetrics() {
        long total = sessionRepository.count();
        long completed = sessionRepository.countBySessionStatus("COMPLETED");
        long escalated = sessionRepository.countBySessionStatus("ESCALATED");
        long resolved = sessionRepository.countByFinalOutcome("RESOLVED");
        long unresolved = sessionRepository.countByFinalOutcome("NOT_RESOLVED");
        long abandoned = sessionRepository.countBySessionStatus("ABANDONED");

        double deflectionRate = total > 0 ? (resolved * 100.0) / total : 0.0;
        double escalationRate = total > 0 ? (escalated * 100.0) / total : 0.0;

        return SupportDeflectionMetricsDto.builder()
                .totalSessions(total)
                .completedSessions(completed + escalated)
                .confirmedResolutions(resolved)
                .unresolvedSessions(unresolved)
                .escalatedSessions(escalated)
                .abandonedSessions(abandoned)
                .deflectionRatePercentage(Math.round(deflectionRate * 10.0) / 10.0)
                .escalationRatePercentage(Math.round(escalationRate * 10.0) / 10.0)
                .build();
    }

    // =========================================================================
    // HELPER METHODS
    // =========================================================================

    private void verifySessionOwnership(SupportTroubleshootingSessionEntity session, UserPrincipal user) {
        if (isSupportStaffOrAdmin(user)) {
            return;
        }
        if (session.getUserId() != null && user != null) {
            if (!session.getUserId().equals(user.getId())) {
                throw new AccessDeniedException("Access denied: You do not own this troubleshooting session");
            }
        }
    }

    private boolean isSupportStaffOrAdmin(UserPrincipal user) {
        if (user == null) return false;
        Set<String> roles = resolveAllUserRoles(user);
        return roles.contains("ROLE_SUPER_ADMIN") || roles.contains("ROLE_ADMIN") ||
                roles.contains("ROLE_SUPPORT_ADMIN") || roles.contains("ROLE_SUPPORT_MANAGER") ||
                roles.contains("ROLE_SUPPORT_AGENT") || roles.contains("ROLE_KNOWLEDGE_BASE_MANAGER");
    }

    private boolean isFlowAccessibleForUser(SupportTroubleshootingFlowEntity flow, Set<String> userRoles) {
        if (flow.getTargetRole() == null || "ALL".equalsIgnoreCase(flow.getTargetRole())) {
            return true;
        }
        String reqRole = flow.getTargetRole().trim().toUpperCase();
        if (!reqRole.startsWith("ROLE_")) {
            reqRole = "ROLE_" + reqRole;
        }
        return userRoles.contains(reqRole) || userRoles.contains("ROLE_SUPER_ADMIN") || userRoles.contains("ROLE_ADMIN");
    }

    private Set<String> resolveAllUserRoles(UserPrincipal user) {
        if (user == null) return Collections.emptySet();
        Set<String> roles = new HashSet<>();
        if (user.getRole() != null) {
            roles.add("ROLE_" + user.getRole().name());
        }
        if (user.getAuthorities() != null) {
            user.getAuthorities().forEach(a -> roles.add(a.getAuthority()));
        }
        if (user.getSupportRoles() != null) {
            roles.addAll(user.getSupportRoles());
        }
        return roles;
    }

    private TroubleshootingNodeDto findNodeById(List<TroubleshootingNodeDto> nodes, String nodeId) {
        if (nodes == null || nodeId == null) return null;
        for (TroubleshootingNodeDto n : nodes) {
            if (nodeId.equalsIgnoreCase(n.getNodeId())) {
                return n;
            }
        }
        return null;
    }

    private TroubleshootingFlowDto mapFlowToDto(SupportTroubleshootingFlowEntity entity) {
        return TroubleshootingFlowDto.builder()
                .flowId(entity.getFlowId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .issueType(entity.getIssueType())
                .applicableContext(entity.getApplicableContext())
                .targetRole(entity.getTargetRole())
                .lifecycleState(entity.getLifecycleState())
                .entryNodeId(entity.getEntryNodeId())
                .nodes(deserializeNodes(entity.getNodesJson()))
                .flowVersion(entity.getFlowVersion())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private TroubleshootingSessionDto mapSessionToDto(
            SupportTroubleshootingSessionEntity session,
            SupportTroubleshootingFlowEntity flow,
            TroubleshootingNodeDto currentNode) {
        return TroubleshootingSessionDto.builder()
                .sessionId(session.getSessionId())
                .flowId(session.getFlowId())
                .flowTitle(flow != null ? flow.getTitle() : session.getFlowId())
                .flowVersion(session.getFlowVersion())
                .userId(session.getUserId())
                .userEmail(session.getUserEmail())
                .companyId(session.getCompanyId())
                .currentNodeId(session.getCurrentNodeId())
                .currentNode(currentNode)
                .sessionStatus(session.getSessionStatus())
                .finalOutcome(session.getFinalOutcome())
                .stepsCompleted(session.getStepsCompleted())
                .history(deserializeHistory(session.getHistoryJson()))
                .ticketReference(session.getTicketReference())
                .startedAt(session.getStartedAt())
                .lastActivityAt(session.getLastActivityAt())
                .completedAt(session.getCompletedAt())
                .build();
    }

    private List<TroubleshootingNodeDto> deserializeNodes(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<TroubleshootingNodeDto>>() {});
        } catch (Exception e) {
            log.error("Failed to deserialize troubleshooting nodes JSON", e);
            return new ArrayList<>();
        }
    }

    private String serializeNodes(List<TroubleshootingNodeDto> nodes) {
        try {
            return objectMapper.writeValueAsString(nodes != null ? nodes : Collections.emptyList());
        } catch (Exception e) {
            log.error("Failed to serialize troubleshooting nodes", e);
            return "[]";
        }
    }

    private List<Map<String, Object>> deserializeHistory(String json) {
        if (json == null || json.isBlank()) return new ArrayList<>();
        try {
            return objectMapper.readValue(json, new TypeReference<List<Map<String, Object>>>() {});
        } catch (Exception e) {
            log.error("Failed to deserialize session history JSON", e);
            return new ArrayList<>();
        }
    }

    private String serializeHistory(List<Map<String, Object>> history) {
        try {
            return objectMapper.writeValueAsString(history != null ? history : Collections.emptyList());
        } catch (Exception e) {
            log.error("Failed to serialize session history", e);
            return "[]";
        }
    }
}

