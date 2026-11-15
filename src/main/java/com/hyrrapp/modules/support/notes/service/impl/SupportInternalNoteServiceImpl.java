package com.hyrrapp.modules.support.notes.service.impl;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.notes.dto.CreateInternalNoteRequest;
import com.hyrrapp.modules.support.notes.dto.InternalNoteDto;
import com.hyrrapp.modules.support.notes.dto.InternalNotesSummaryDto;
import com.hyrrapp.modules.support.notes.service.SupportInternalNoteService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Lazy;
import org.springframework.core.io.ClassPathResource;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.io.InputStream;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

@Service
public class SupportInternalNoteServiceImpl implements SupportInternalNoteService {

    private static final Logger log = LoggerFactory.getLogger(SupportInternalNoteServiceImpl.class);

    private final ObjectMapper objectMapper;
    private final SupportTicketService supportTicketService;
    private final TicketHistoryService ticketHistoryService;

    private final Map<Long, InternalNoteDto> notesById = new ConcurrentHashMap<>();
    private final Map<String, List<InternalNoteDto>> notesByTicket = new ConcurrentHashMap<>();
    private final AtomicLong noteIdSequence = new AtomicLong(100);

    public SupportInternalNoteServiceImpl(
            ObjectMapper objectMapper,
            @Lazy SupportTicketService supportTicketService,
            TicketHistoryService ticketHistoryService) {
        this.objectMapper = objectMapper;
        this.supportTicketService = supportTicketService;
        this.ticketHistoryService = ticketHistoryService;
    }

    @PostConstruct
    public void init() {
        try {
            ClassPathResource resource = new ClassPathResource("architecture/support-internal-notes-catalog.json");
            if (resource.exists()) {
                try (InputStream is = resource.getInputStream()) {
                    JsonNode root = objectMapper.readTree(is);
                    if (root.has("seedNotes")) {
                        root.path("seedNotes").forEach(this::loadSeedNote);
                    }
                }
            }
            log.info("Initialized SupportInternalNoteService with {} notes", notesById.size());
        } catch (Exception ex) {
            log.warn("Failed to load seed notes from catalog: {}", ex.getMessage());
        }
    }

    private void loadSeedNote(JsonNode n) {
        try {
            long id = n.path("id").asLong();
            String noteId = n.path("noteId").asText("INOTE-" + id);
            String ticketRef = n.path("ticketReference").asText().toUpperCase();
            Long authorId = n.path("authorUserId").asLong(101L);
            String authorName = n.path("authorName").asText("Sarah Agent");
            String authorEmail = n.path("authorEmail").asText("agent@hyrrapp.com");
            String authorRole = n.path("authorRole").asText("ROLE_SUPPORT_AGENT");
            String content = n.path("content").asText();
            String noteType = n.path("noteType").asText("NOTE");
            Long parentId = n.hasNonNull("parentNoteId") ? n.path("parentNoteId").asLong() : null;
            String visibility = n.path("visibility").asText("INTERNAL_ONLY");
            String companyId = n.path("companyId").asText("GLOBAL");
            Instant createdAt = n.hasNonNull("createdAt") ? Instant.parse(n.path("createdAt").asText()) : Instant.now();

            List<InternalNoteDto> replies = new CopyOnWriteArrayList<>();
            if (n.has("replies")) {
                n.path("replies").forEach(r -> {
                    long rId = r.path("id").asLong();
                    String rNoteId = r.path("noteId").asText("INOTE-" + rId);
                    String rRef = r.path("ticketReference").asText().toUpperCase();
                    Long rAuthorId = r.path("authorUserId").asLong(102L);
                    String rAuthorName = r.path("authorName").asText("Alex Tier2");
                    String rAuthorEmail = r.path("authorEmail").asText("tech.lead@hyrrapp.com");
                    String rAuthorRole = r.path("authorRole").asText("ROLE_SUPPORT_SPECIALIST");
                    String rContent = r.path("content").asText();
                    String rType = r.path("noteType").asText("DISCUSSION_REPLY");
                    Long rParentId = r.hasNonNull("parentNoteId") ? r.path("parentNoteId").asLong() : id;
                    Instant rCreated = r.hasNonNull("createdAt") ? Instant.parse(r.path("createdAt").asText()) : Instant.now();

                    InternalNoteDto replyDto = InternalNoteDto.builder()
                            .id(rId)
                            .noteId(rNoteId)
                            .ticketReference(rRef)
                            .authorUserId(rAuthorId)
                            .authorName(rAuthorName)
                            .authorEmail(rAuthorEmail)
                            .authorRole(rAuthorRole)
                            .content(rContent)
                            .noteType(rType)
                            .parentNoteId(rParentId)
                            .visibility("INTERNAL_ONLY")
                            .companyId(companyId)
                            .isEdited(false)
                            .replies(new CopyOnWriteArrayList<>())
                            .replyCount(0)
                            .createdAt(rCreated)
                            .updatedAt(rCreated)
                            .version(0L)
                            .build();

                    notesById.put(rId, replyDto);
                    replies.add(replyDto);
                    if (rId >= noteIdSequence.get()) {
                        noteIdSequence.set(rId + 1);
                    }
                });
            }

            InternalNoteDto note = InternalNoteDto.builder()
                    .id(id)
                    .noteId(noteId)
                    .ticketReference(ticketRef)
                    .authorUserId(authorId)
                    .authorName(authorName)
                    .authorEmail(authorEmail)
                    .authorRole(authorRole)
                    .content(content)
                    .noteType(noteType)
                    .parentNoteId(parentId)
                    .visibility(visibility)
                    .companyId(companyId)
                    .isEdited(false)
                    .replies(replies)
                    .replyCount(replies.size())
                    .createdAt(createdAt)
                    .updatedAt(createdAt)
                    .version(0L)
                    .build();

            notesById.put(id, note);
            notesByTicket.computeIfAbsent(ticketRef, k -> new CopyOnWriteArrayList<>()).add(note);
            if (id >= noteIdSequence.get()) {
                noteIdSequence.set(id + 1);
            }
        } catch (Exception ex) {
            log.warn("Error parsing seed note: {}", ex.getMessage());
        }
    }

    @Override
    public InternalNoteDto createInternalNote(
            String ticketReference,
            CreateInternalNoteRequest request,
            Long authorId,
            String authorEmail,
            String authorName,
            String authorRole,
            String callerCompanyId) {

        if (ticketReference == null || ticketReference.trim().isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        String normRef = ticketReference.trim().toUpperCase();

        TicketDto ticket = getAuthorizedTicket(normRef, callerCompanyId);

        // Security role check: only support personnel can add internal notes
        validateSupportRole(authorRole);

        // Content validation
        if (request == null || request.getContent() == null || request.getContent().trim().isBlank()) {
            throw new BadRequestException("Note content must not be blank");
        }
        String trimmed = request.getContent().trim();
        if (trimmed.length() > 4000) {
            throw new BadRequestException("Note content exceeds maximum allowed length of 4000 characters");
        }

        long id = noteIdSequence.incrementAndGet();
        String noteId = "INOTE-" + String.format("%03d", id);
        Instant now = Instant.now();

        InternalNoteDto note = InternalNoteDto.builder()
                .id(id)
                .noteId(noteId)
                .ticketReference(normRef)
                .authorUserId(authorId != null ? authorId : 101L)
                .authorName(authorName != null ? authorName : "Support Specialist")
                .authorEmail(authorEmail != null ? authorEmail : "agent@hyrrapp.com")
                .authorRole(authorRole != null ? authorRole : "ROLE_SUPPORT_AGENT")
                .content(trimmed)
                .noteType("NOTE")
                .parentNoteId(null)
                .visibility("INTERNAL_ONLY")
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                .isEdited(false)
                .replies(new CopyOnWriteArrayList<>())
                .replyCount(0)
                .createdAt(now)
                .updatedAt(now)
                .version(0L)
                .build();

        notesById.put(id, note);
        notesByTicket.computeIfAbsent(normRef, k -> new CopyOnWriteArrayList<>()).add(note);

        // Audit Logging to Module 25 Ticket History (strictly with INTERNAL_ONLY visibility)
        if (ticketHistoryService != null) {
            try {
                ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                        .ticketId(ticket.getId())
                        .publicReference(normRef)
                        .activityType("INTERNAL_NOTE_ADDED")
                        .summary("Internal staff note added by " + note.getAuthorName())
                        .description("Private team note recorded (" + trimmed.length() + " chars)")
                        .visibility("INTERNAL_ONLY")
                        .actorUserId(note.getAuthorUserId())
                        .actorEmail(note.getAuthorEmail())
                        .actorDisplayName(note.getAuthorName())
                        .actorType("SUPPORT_STAFF")
                        .createdAt(now)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to log internal note activity to history: {}", ex.getMessage());
            }
        }

        log.info("Created internal note {} on ticket {} by user {}", noteId, normRef, authorEmail);
        return note;
    }

    @Override
    public InternalNoteDto replyToInternalNote(
            String ticketReference,
            Long parentNoteId,
            CreateInternalNoteRequest request,
            Long authorId,
            String authorEmail,
            String authorName,
            String authorRole,
            String callerCompanyId) {

        if (ticketReference == null || ticketReference.trim().isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        if (parentNoteId == null) {
            throw new BadRequestException("Parent note ID is required to reply");
        }
        String normRef = ticketReference.trim().toUpperCase();

        TicketDto ticket = getAuthorizedTicket(normRef, callerCompanyId);
        validateSupportRole(authorRole);

        InternalNoteDto parent = notesById.get(parentNoteId);
        if (parent == null || !parent.getTicketReference().equalsIgnoreCase(normRef)) {
            throw new ResourceNotFoundException("Parent internal note #" + parentNoteId + " not found on ticket " + normRef);
        }
        if (parent.getParentNoteId() != null) {
            throw new BadRequestException("Multi-level nested replies are not permitted; reply directly to the top-level note #" + parent.getParentNoteId());
        }

        if (request == null || request.getContent() == null || request.getContent().trim().isBlank()) {
            throw new BadRequestException("Reply content must not be blank");
        }
        String trimmed = request.getContent().trim();
        if (trimmed.length() > 4000) {
            throw new BadRequestException("Reply content exceeds maximum allowed length of 4000 characters");
        }

        long id = noteIdSequence.incrementAndGet();
        String noteId = "INOTE-" + String.format("%03d", id);
        Instant now = Instant.now();

        InternalNoteDto reply = InternalNoteDto.builder()
                .id(id)
                .noteId(noteId)
                .ticketReference(normRef)
                .authorUserId(authorId != null ? authorId : 101L)
                .authorName(authorName != null ? authorName : "Support Specialist")
                .authorEmail(authorEmail != null ? authorEmail : "agent@hyrrapp.com")
                .authorRole(authorRole != null ? authorRole : "ROLE_SUPPORT_AGENT")
                .content(trimmed)
                .noteType("DISCUSSION_REPLY")
                .parentNoteId(parent.getId())
                .visibility("INTERNAL_ONLY")
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                .isEdited(false)
                .replies(new CopyOnWriteArrayList<>())
                .replyCount(0)
                .createdAt(now)
                .updatedAt(now)
                .version(0L)
                .build();

        notesById.put(id, reply);
        parent.getReplies().add(reply);
        parent.setReplyCount(parent.getReplies().size());

        // Audit Logging
        if (ticketHistoryService != null) {
            try {
                ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                        .ticketId(ticket.getId())
                        .publicReference(normRef)
                        .activityType("INTERNAL_REPLY_ADDED")
                        .summary("Internal discussion reply added by " + reply.getAuthorName() + " to note #" + parentNoteId)
                        .description("Private team reply recorded (" + trimmed.length() + " chars)")
                        .visibility("INTERNAL_ONLY")
                        .actorUserId(reply.getAuthorUserId())
                        .actorEmail(reply.getAuthorEmail())
                        .actorDisplayName(reply.getAuthorName())
                        .actorType("SUPPORT_STAFF")
                        .createdAt(now)
                        .build());
            } catch (Exception ex) {
                log.warn("Failed to log internal reply activity to history: {}", ex.getMessage());
            }
        }

        log.info("Created internal discussion reply {} on note #{} (ticket {}) by user {}", noteId, parentNoteId, normRef, authorEmail);
        return reply;
    }

    @Override
    public List<InternalNoteDto> getInternalNotes(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String callerCompanyId) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access denied: Internal notes and private discussions are strictly restricted to support personnel");
        }
        if (ticketReference == null || ticketReference.trim().isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        String normRef = ticketReference.trim().toUpperCase();

        getAuthorizedTicket(normRef, callerCompanyId);

        List<InternalNoteDto> ticketNotes = notesByTicket.getOrDefault(normRef, Collections.emptyList());
        return ticketNotes.stream()
                .filter(n -> n.getParentNoteId() == null) // only top-level notes, replies are nested
                .sorted(Comparator.comparing(InternalNoteDto::getCreatedAt))
                .collect(Collectors.toList());
    }

    @Override
    public InternalNoteDto getInternalNoteById(
            String ticketReference,
            Long noteId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String callerCompanyId) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Access denied: Internal notes are strictly restricted to support personnel");
        }
        if (ticketReference == null || ticketReference.trim().isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        if (noteId == null) {
            throw new BadRequestException("Note ID is required");
        }
        String normRef = ticketReference.trim().toUpperCase();

        getAuthorizedTicket(normRef, callerCompanyId);

        InternalNoteDto note = notesById.get(noteId);
        if (note == null || !note.getTicketReference().equalsIgnoreCase(normRef)) {
            throw new ResourceNotFoundException("Internal note #" + noteId + " not found on ticket " + normRef);
        }
        return note;
    }

    @Override
    public InternalNotesSummaryDto getInternalNotesSummary(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String callerCompanyId) {

        List<InternalNoteDto> topNotes = getInternalNotes(ticketReference, callerUserId, callerEmail, isSupportStaff, callerCompanyId);
        int totalReplies = topNotes.stream().mapToInt(InternalNoteDto::getReplyCount).sum();

        return InternalNotesSummaryDto.builder()
                .ticketReference(ticketReference.trim().toUpperCase())
                .totalNotes(topNotes.size())
                .totalReplies(totalReplies)
                .notes(topNotes)
                .build();
    }

    private TicketDto getAuthorizedTicket(String normRef, String callerCompanyId) {
        TicketDto ticket;
        try {
            ticket = supportTicketService != null
                    ? supportTicketService.findTicketByReference(normRef).orElse(null)
                    : null;
        } catch (Exception ex) {
            ticket = null;
        }

        if (ticket == null) {
            throw new ResourceNotFoundException("Support ticket not found: " + normRef);
        }

        // Tenant scope check
        if (callerCompanyId != null && !"GLOBAL".equalsIgnoreCase(callerCompanyId) && !callerCompanyId.isBlank()) {
            if (ticket.getCompanyId() != null && !callerCompanyId.equalsIgnoreCase(ticket.getCompanyId())) {
                throw new AccessDeniedException("Tenant isolation violation: Cannot access internal notes for ticket belonging to another company");
            }
        }

        return ticket;
    }

    private void validateSupportRole(String authorRole) {
        if (authorRole == null) {
            throw new AccessDeniedException("Access denied: Role context missing");
        }
        String upper = authorRole.toUpperCase();
        boolean isSupport = upper.contains("SUPPORT_") || upper.contains("ADMIN");
        if (!isSupport) {
            throw new AccessDeniedException("Access denied: Caller lacks support staff authorization");
        }
    }
}
