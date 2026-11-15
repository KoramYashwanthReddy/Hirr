package com.hyrrapp.modules.support.reply.ai.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.reply.ai.dto.AiConversationSummaryResponse;
import com.hyrrapp.modules.support.reply.ai.entity.AiConversationSummaryEntity;
import com.hyrrapp.modules.support.reply.ai.repository.AiConversationSummaryRepository;
import com.hyrrapp.modules.support.reply.ai.service.AgentConversationSummarizationService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentConversationSummarizationServiceImpl implements AgentConversationSummarizationService {

    private final AiConversationSummaryRepository summaryRepository;
    private final SupportTicketService supportTicketService;
    private final SupportConversationService conversationService;

    @Autowired(required = false)
    private AiSupportService aiSupportService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public AiConversationSummaryResponse generateSummary(
            String ticketReference,
            String actorUserId,
            String actorRole,
            String companyScope
    ) {
        log.info("Generating AI conversation summary for ticket: {} by user: {}", ticketReference, actorUserId);

        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        Long actorId = parseUserId(actorUserId);

        // Fetch conversation history
        SupportMessagePageResponse msgPage = conversationService.getConversationMessages(
                ticketReference, 0, 50, actorId, "agent@hyrrapp.internal", true, companyScope
        );
        List<SupportMessageDto> messages = msgPage != null && msgPage.getMessages() != null
                ? msgPage.getMessages() : List.of();

        String latestMsgId = messages.isEmpty() ? "NONE" : messages.get(messages.size() - 1).getMessageId();
        int messageCount = messages.size();

        // Check if existing summary is already fresh
        Optional<AiConversationSummaryEntity> existingOpt = summaryRepository.findTopByTicketReferenceOrderByCreatedAtDesc(ticketReference);
        if (existingOpt.isPresent()) {
            AiConversationSummaryEntity existing = existingOpt.get();
            if (Objects.equals(existing.getLatestSourceMessageId(), latestMsgId) && existing.getSourceMessageCount() == messageCount && !Boolean.TRUE.equals(existing.getIsStale())) {
                log.info("Returning fresh cached conversation summary for ticket: {}", ticketReference);
                return mapToDto(existing);
            }
        }

        // Construct Summarization Prompt
        String prompt = buildSummaryPrompt(ticket, messages);

        // Execute AI Operation or Deterministic Fallback
        AiConversationSummaryEntity summary = null;
        if (aiSupportService != null) {
            try {
                ExecuteAiOperationRequest aiReq = ExecuteAiOperationRequest.builder()
                        .operationType("CONVERSATION_SUMMARIZATION")
                        .prompt(prompt)
                        .dataClassification("INTERNAL")
                        .companyId(ticket.getCompanyId())
                        .build();

                ExecuteAiOperationResponse aiRes = aiSupportService.executeOperation(aiReq, actorUserId, actorRole);
                if (aiRes != null && "SUCCESS".equalsIgnoreCase(aiRes.getExecutionStatus()) && aiRes.getContent() != null) {
                    summary = parseSummaryFromJson(aiRes.getContent(), ticketReference, ticket.getCompanyId(), messageCount, latestMsgId, actorUserId);
                }
            } catch (Exception e) {
                log.warn("AI conversation summarization failed: {}. Falling back to deterministic structured summary.", e.getMessage());
            }
        }

        if (summary == null) {
            summary = generateDeterministicSummary(ticket, messages, messageCount, latestMsgId, actorUserId);
        }

        summaryRepository.save(summary);
        return mapToDto(summary);
    }

    @Override
    @Transactional(readOnly = true)
    public AiConversationSummaryResponse getLatestSummary(String ticketReference) {
        return summaryRepository.findTopByTicketReferenceOrderByCreatedAtDesc(ticketReference)
                .map(this::mapToDto)
                .orElse(null);
    }

    private String buildSummaryPrompt(TicketDto ticket, List<SupportMessageDto> messages) {
        StringBuilder sb = new StringBuilder();
        sb.append("Summarize the following support ticket conversation into structured JSON.\n");
        sb.append("Ticket Subject: ").append(ticket.getSubject()).append("\n");
        sb.append("Ticket Description: ").append(ticket.getDescription()).append("\n");
        sb.append("Current Status: ").append(ticket.getStatus()).append("\n\n");
        sb.append("Messages:\n");

        for (SupportMessageDto m : messages) {
            sb.append("[").append(m.getSenderType()).append("] ").append(m.getSenderName() != null ? m.getSenderName() : "User")
              .append(": ").append(m.getContent()).append("\n");
        }

        sb.append("\nReturn strictly JSON with keys: issueOverview, customerObjective, importantFacts, attemptedActions, currentStatus, outstandingQuestions, unresolvedIssues, suggestedNextSteps");
        return sb.toString();
    }

    private AiConversationSummaryEntity parseSummaryFromJson(String json, String ticketRef, String companyId, int count, String latestMsgId, String actorUserId) {
        try {
            JsonNode n = objectMapper.readTree(json);
            return AiConversationSummaryEntity.builder()
                    .summaryId("SUM-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                    .ticketReference(ticketRef)
                    .companyId(companyId)
                    .issueOverview(n.path("issueOverview").asText("Reported issue overview"))
                    .customerObjective(n.path("customerObjective").asText("Resolution of inquiry"))
                    .importantFacts(n.path("importantFacts").asText("Facts gathered from ticket"))
                    .attemptedActions(n.path("attemptedActions").asText("Troubleshooting steps tried"))
                    .currentStatus(n.path("currentStatus").asText("OPEN"))
                    .outstandingQuestions(n.path("outstandingQuestions").asText("None pending"))
                    .unresolvedIssues(n.path("unresolvedIssues").asText("In progress"))
                    .suggestedNextSteps(n.path("suggestedNextSteps").asText("Awaiting agent review"))
                    .sourceMessageCount(count)
                    .latestSourceMessageId(latestMsgId)
                    .isStale(false)
                    .createdByUserId(actorUserId)
                    .build();
        } catch (Exception e) {
            log.warn("Failed to parse AI summary JSON: {}", e.getMessage());
            return null;
        }
    }

    private AiConversationSummaryEntity generateDeterministicSummary(TicketDto ticket, List<SupportMessageDto> messages, int count, String latestMsgId, String actorUserId) {
        String facts = "Ticket created by requester with priority " + ticket.getPriority();
        String attempted = "Initial customer report submitted via " + (ticket.getChannel() != null ? ticket.getChannel() : "WEB_PORTAL");

        return AiConversationSummaryEntity.builder()
                .summaryId("SUM-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase())
                .ticketReference(ticket.getPublicReference())
                .companyId(ticket.getCompanyId())
                .issueOverview(ticket.getSubject() + ": " + ticket.getDescription())
                .customerObjective("Resolve reported support case with reference " + ticket.getPublicReference())
                .importantFacts(facts)
                .attemptedActions(attempted)
                .currentStatus(ticket.getStatus())
                .outstandingQuestions("Awaiting agent diagnostic assessment.")
                .unresolvedIssues("Reported problem pending troubleshooting confirmation.")
                .suggestedNextSteps("Review knowledge articles and customer timeline.")
                .sourceMessageCount(count)
                .latestSourceMessageId(latestMsgId)
                .isStale(false)
                .createdByUserId(actorUserId)
                .build();
    }

    private Long parseUserId(String id) {
        try {
            return Long.parseLong(id);
        } catch (Exception e) {
            return 1L;
        }
    }

    private AiConversationSummaryResponse mapToDto(AiConversationSummaryEntity e) {
        return AiConversationSummaryResponse.builder()
                .summaryId(e.getSummaryId())
                .ticketReference(e.getTicketReference())
                .issueOverview(e.getIssueOverview())
                .customerObjective(e.getCustomerObjective())
                .importantFacts(e.getImportantFacts())
                .attemptedActions(e.getAttemptedActions())
                .currentStatus(e.getCurrentStatus())
                .outstandingQuestions(e.getOutstandingQuestions())
                .unresolvedIssues(e.getUnresolvedIssues())
                .suggestedNextSteps(e.getSuggestedNextSteps())
                .sourceMessageCount(e.getSourceMessageCount())
                .latestSourceMessageId(e.getLatestSourceMessageId())
                .isStale(e.getIsStale())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

