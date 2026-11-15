package com.hyrrapp.modules.support.reply.ai.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationRequest;
import com.hyrrapp.modules.support.ai.dto.ExecuteAiOperationResponse;
import com.hyrrapp.modules.support.ai.service.AiSupportService;
import com.hyrrapp.modules.support.conversation.dto.SupportMessageDto;
import com.hyrrapp.modules.support.conversation.dto.SupportMessagePageResponse;
import com.hyrrapp.modules.support.conversation.service.SupportConversationService;
import com.hyrrapp.modules.support.knowledge.entity.SupportKnowledgeArticleEntity;
import com.hyrrapp.modules.support.knowledge.repository.SupportKnowledgeArticleRepository;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import com.hyrrapp.modules.support.reply.ai.dto.AiReplyDraftResponse;
import com.hyrrapp.modules.support.reply.ai.dto.GenerateReplyDraftRequest;
import com.hyrrapp.modules.support.reply.ai.entity.AiReplyDraftEntity;
import com.hyrrapp.modules.support.reply.ai.repository.AiReplyDraftRepository;
import com.hyrrapp.modules.support.reply.ai.service.AgentReplyAssistanceService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class AgentReplyAssistanceServiceImpl implements AgentReplyAssistanceService {

    private final AiReplyDraftRepository draftRepository;
    private final SupportTicketService supportTicketService;
    private final SupportConversationService conversationService;
    private final SupportInternalNoteService internalNoteService;
    private final SupportKnowledgeArticleRepository articleRepository;

    @Autowired(required = false)
    private AiSupportService aiSupportService;

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public AiReplyDraftResponse generateReplyDraft(
            String ticketReference,
            GenerateReplyDraftRequest request,
            String actorUserId,
            String actorRole,
            String companyScope
    ) {
        long startTime = System.currentTimeMillis();
        log.info("Generating AI reply draft for ticket: {} by agent: {}", ticketReference, actorUserId);

        TicketDto ticket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        Long actorId = parseUserId(actorUserId);

        // 1. Fetch public messages
        SupportMessagePageResponse msgPage = conversationService.getConversationMessages(
                ticketReference, 0, 15, actorId, "agent@hyrrapp.internal", true, companyScope
        );
        List<SupportMessageDto> messages = msgPage != null && msgPage.getMessages() != null
                ? msgPage.getMessages() : List.of();

        // 2. Fetch internal notes strictly for background context comprehension (NEVER for direct text insertion)
        List<InternalNoteDto> notes = List.of();
        if (request.isIncludeInternalNotes()) {
            try {
                notes = internalNoteService.getInternalNotes(ticketReference, actorId, "agent@hyrrapp.internal", true, companyScope);
            } catch (Exception e) {
                log.warn("Internal notes access skipped: {}", e.getMessage());
            }
        }

        // 3. Assemble Grounding Knowledge Articles
        List<String> articleRefs = new ArrayList<>();
        if (request.getReferenceArticleIds() != null && !request.getReferenceArticleIds().isEmpty()) {
            articleRefs.addAll(request.getReferenceArticleIds());
        }

        StringBuilder knowledgeContext = new StringBuilder();
        for (String artId : articleRefs) {
            articleRepository.findByArticleId(artId).ifPresent(art -> {
                knowledgeContext.append("Article [").append(art.getTitle()).append("]: ")
                        .append(art.getSummary()).append("\n");
            });
        }

        // 4. Construct Prompt
        String prompt = buildPrompt(ticket, messages, notes, knowledgeContext.toString(), request);

        // 5. Invoke Module 81 AI Support Service or Fallback
        boolean aiAssisted = false;
        String draftText = null;

        if (aiSupportService != null) {
            try {
                ExecuteAiOperationRequest aiReq = ExecuteAiOperationRequest.builder()
                        .operationType("AGENT_REPLY_ASSISTANCE")
                        .prompt(prompt)
                        .dataClassification("INTERNAL")
                        .companyId(ticket.getCompanyId())
                        .build();

                ExecuteAiOperationResponse aiRes = aiSupportService.executeOperation(aiReq, actorUserId, actorRole);
                if (aiRes != null && "SUCCESS".equalsIgnoreCase(aiRes.getExecutionStatus()) && aiRes.getContent() != null) {
                    draftText = parseDraftFromResponse(aiRes.getContent());
                    aiAssisted = true;
                }
            } catch (Exception e) {
                log.warn("AI reply generation failed: {}. Falling back to deterministic template.", e.getMessage());
            }
        }

        if (draftText == null || draftText.isBlank()) {
            draftText = generateDeterministicDraft(ticket, request);
        }

        // 6. Security Invariant: Scrub any potential accidental internal note leakage
        draftText = sanitizeCustomerDraft(draftText);

        long executionTime = System.currentTimeMillis() - startTime;
        String draftId = "DFT-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase();

        AiReplyDraftEntity entity = AiReplyDraftEntity.builder()
                .draftId(draftId)
                .ticketReference(ticketReference)
                .companyId(ticket.getCompanyId())
                .creatorUserId(actorUserId)
                .creatorRole(actorRole)
                .draftContent(draftText)
                .refinementType(request.getRefinementType())
                .status("READY")
                .referencedArticleIds(String.join(",", articleRefs))
                .aiAssisted(aiAssisted)
                .executionTimeMs(executionTime)
                .build();

        draftRepository.save(entity);

        return mapToDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public AiReplyDraftResponse getLatestDraft(String ticketReference) {
        return draftRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference).stream()
                .findFirst()
                .map(this::mapToDto)
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AiReplyDraftResponse> listDraftsForTicket(String ticketReference) {
        return draftRepository.findByTicketReferenceOrderByCreatedAtDesc(ticketReference).stream()
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public AiReplyDraftResponse markDraftInserted(String ticketReference, String draftId, String actorUserId, String actorRole) {
        AiReplyDraftEntity draft = draftRepository.findByDraftId(draftId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found: " + draftId));

        if (!draft.getTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new IllegalArgumentException("Ticket reference mismatch.");
        }

        draft.setStatus("INSERTED");
        draftRepository.save(draft);
        return mapToDto(draft);
    }

    @Override
    @Transactional
    public AiReplyDraftResponse discardDraft(String ticketReference, String draftId, String actorUserId, String actorRole) {
        AiReplyDraftEntity draft = draftRepository.findByDraftId(draftId)
                .orElseThrow(() -> new IllegalArgumentException("Draft not found: " + draftId));

        if (!draft.getTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new IllegalArgumentException("Ticket reference mismatch.");
        }

        draft.setStatus("DISCARDED");
        draftRepository.save(draft);
        return mapToDto(draft);
    }

    private String buildPrompt(TicketDto ticket, List<SupportMessageDto> messages, List<InternalNoteDto> notes, String knowledge, GenerateReplyDraftRequest req) {
        StringBuilder sb = new StringBuilder();
        sb.append("You are an enterprise support copilot for HirrApp. Prepare a professional, customer-facing response draft.\n");
        sb.append("CRITICAL INVARIANT: DO NOT reveal internal notes, staff identities, or unverified promises.\n\n");
        sb.append("Ticket Subject: ").append(ticket.getSubject()).append("\n");
        sb.append("Problem Description: ").append(ticket.getDescription()).append("\n");
        sb.append("Category: ").append(ticket.getCategoryName() != null ? ticket.getCategoryName() : "General Support").append("\n");

        if (req.getRefinementType() != null) {
            sb.append("Refinement Directive: ").append(req.getRefinementType()).append("\n");
        }
        if (req.getCustomInstruction() != null) {
            sb.append("Agent Directive: ").append(req.getCustomInstruction()).append("\n");
        }

        if (!knowledge.isBlank()) {
            sb.append("\nApproved Knowledge References:\n").append(knowledge).append("\n");
        }

        sb.append("\nRecent Customer Conversation:\n");
        for (SupportMessageDto msg : messages) {
            sb.append("[").append(msg.getSenderType()).append("]: ").append(msg.getContent()).append("\n");
        }

        if (!notes.isEmpty()) {
            sb.append("\nInternal Notes (FOR CONTEXT COMPREHENSION ONLY - DO NOT QUOTE):\n");
            for (InternalNoteDto n : notes) {
                sb.append("[INTERNAL]: ").append(n.getContent()).append("\n");
            }
        }

        sb.append("\nReturn JSON format: {\"draft\": \"<suggested reply text>\"}");
        return sb.toString();
    }

    private String parseDraftFromResponse(String content) {
        try {
            JsonNode node = objectMapper.readTree(content);
            if (node.hasNonNull("draft")) {
                return node.path("draft").asText();
            }
        } catch (Exception ignored) {}
        return content;
    }

    private String generateDeterministicDraft(TicketDto ticket, GenerateReplyDraftRequest req) {
        String greeting = "Hello,\n\nThank you for contacting HirrApp Enterprise Support regarding: \"" + ticket.getSubject() + "\".\n\n";
        String body = "We have reviewed your request and are actively investigating the issue. ";

        if ("REQUEST_CLARIFICATION".equalsIgnoreCase(req.getRefinementType())) {
            body += "Could you please provide the exact error message or screenshot along with the timestamp of the event?";
        } else if ("MAKE_SHORTER".equalsIgnoreCase(req.getRefinementType())) {
            body += "We are reviewing your submission and will provide an update shortly.";
        } else {
            body += "Our team has initiated the required diagnostic checks. Please rest assured we are prioritizing your resolution.";
        }

        String closing = "\n\nBest regards,\nHirrApp Support Team";
        return greeting + body + closing;
    }

    private String sanitizeCustomerDraft(String text) {
        if (text == null) return "";
        // Scrub internal staff markers and confidential patterns
        return text.replaceAll("(?i)\\[INTERNAL\\].*", "")
                   .replaceAll("(?i)confidential note:.*", "")
                   .trim();
    }

    private Long parseUserId(String id) {
        try {
            return Long.parseLong(id);
        } catch (Exception e) {
            return 1L;
        }
    }

    private AiReplyDraftResponse mapToDto(AiReplyDraftEntity e) {
        List<String> articles = e.getReferencedArticleIds() != null && !e.getReferencedArticleIds().isBlank()
                ? Arrays.asList(e.getReferencedArticleIds().split(","))
                : List.of();

        return AiReplyDraftResponse.builder()
                .draftId(e.getDraftId())
                .ticketReference(e.getTicketReference())
                .draftContent(e.getDraftContent())
                .refinementType(e.getRefinementType())
                .status(e.getStatus())
                .referencedArticleIds(articles)
                .aiAssisted(e.getAiAssisted())
                .executionTimeMs(e.getExecutionTimeMs())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .build();
    }
}

