package com.hyrrapp.modules.support.attachment.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.attachment.dto.AttachmentSummaryDto;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentDto;
import com.hyrrapp.modules.support.attachment.dto.SupportAttachmentEvidenceDto;
import com.hyrrapp.modules.support.attachment.dto.SupportRetentionPolicyDto;
import com.hyrrapp.modules.support.attachment.entity.SupportAttachmentEntity;
import com.hyrrapp.modules.support.attachment.repository.SupportAttachmentRepository;
import com.hyrrapp.modules.support.attachment.security.AttachmentValidationPipeline;
import com.hyrrapp.modules.support.attachment.service.SupportAttachmentService;
import com.hyrrapp.modules.support.attachment.service.SupportEvidenceRetentionService;
import com.hyrrapp.modules.support.attachment.storage.SupportAttachmentStorageService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.history.dto.TicketHistoryRecordDto;
import com.hyrrapp.modules.support.ticket.history.service.TicketHistoryService;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import jakarta.annotation.PostConstruct;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Lazy;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
public class SupportAttachmentServiceImpl implements SupportAttachmentService {

    public static final long MAX_FILE_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB

    private static final Set<String> ALLOWED_EXTENSIONS = Set.of(
            "png", "jpg", "jpeg", "gif", "webp",
            "pdf", "txt", "csv", "docx", "xlsx", "log", "json"
    );

    private static final Set<String> PROHIBITED_EXTENSIONS = Set.of(
            "exe", "bat", "cmd", "sh", "ps1", "vbs", "js", "jar", "war", "php", "py", "dll", "so", "com", "scr"
    );

    private final SupportAttachmentStorageService storageService;
    private final SupportAttachmentRepository attachmentRepository;
    private final SupportTicketService supportTicketService;
    private final TicketHistoryService ticketHistoryService;
    private final AttachmentValidationPipeline validationPipeline;
    private final SupportEvidenceRetentionService evidenceRetentionService;

    @Autowired
    public SupportAttachmentServiceImpl(
            ObjectMapper objectMapper,
            SupportAttachmentStorageService storageService,
            SupportAttachmentRepository attachmentRepository,
            @Lazy SupportTicketService supportTicketService,
            @Lazy TicketHistoryService ticketHistoryService,
            @Autowired(required = false) AttachmentValidationPipeline validationPipeline,
            @Autowired(required = false) @Lazy SupportEvidenceRetentionService evidenceRetentionService) {
        this.storageService = storageService;
        this.attachmentRepository = attachmentRepository;
        this.supportTicketService = supportTicketService;
        this.ticketHistoryService = ticketHistoryService;
        this.validationPipeline = validationPipeline;
        this.evidenceRetentionService = evidenceRetentionService;
    }

    public SupportAttachmentServiceImpl(
            ObjectMapper objectMapper,
            SupportAttachmentStorageService storageService,
            SupportAttachmentRepository attachmentRepository,
            SupportTicketService supportTicketService,
            TicketHistoryService ticketHistoryService,
            AttachmentValidationPipeline validationPipeline) {
        this(objectMapper, storageService, attachmentRepository, supportTicketService, ticketHistoryService, validationPipeline, null);
    }

    public SupportAttachmentServiceImpl(
            ObjectMapper objectMapper,
            SupportAttachmentStorageService storageService,
            SupportAttachmentRepository attachmentRepository,
            SupportTicketService supportTicketService,
            TicketHistoryService ticketHistoryService) {
        this(objectMapper, storageService, attachmentRepository, supportTicketService, ticketHistoryService, null, null);
    }

    @PostConstruct
    public void init() {
        if (attachmentRepository == null) {
            throw new IllegalStateException("Support attachment persistence is required");
        }
        log.info("Initialized SupportAttachmentService with repository-backed attachment access");
    }

    @Override
    public SupportAttachmentDto uploadAttachment(
            String ticketReference,
            MultipartFile file,
            String messageId,
            String noteId,
            String requestedVisibility,
            Long callerUserId,
            String callerEmail,
            String callerName,
            String callerRole,
            boolean isSupportStaff,
            String companyScope) {

        if (callerUserId == null || callerEmail == null || callerEmail.isBlank()) {
            throw new AccessDeniedException("A persisted authenticated user is required to upload support attachments");
        }

        // 1. Authorize ticket access and resolve company
        TicketDto ticket = validateTicketAndAccess(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);

        // 2. Validate file parameters
        validateUploadFile(file);

        // 3. Resolve caller identity & role
        String uploaderType = isSupportStaff ? "AGENT" : "CUSTOMER";
        String uploaderRole = callerRole != null ? callerRole : (isSupportStaff ? "ROLE_SUPPORT_AGENT" : "ROLE_USER");
        String uploaderName = (callerName != null && !callerName.isBlank()) ? callerName : (isSupportStaff ? "Support Staff" : "Customer");
        String uploaderEmail = callerEmail;

        // 4. Resolve visibility & validate associations
        String visibility = (requestedVisibility != null && !requestedVisibility.isBlank())
                ? requestedVisibility.trim().toUpperCase()
                : "PUBLIC";
        if (!Set.of("PUBLIC", "INTERNAL", "INTERNAL_ONLY").contains(visibility)) {
            throw new BadRequestException("Attachment visibility must be PUBLIC or INTERNAL");
        }
        if ("INTERNAL_ONLY".equals(visibility)) {
            visibility = "INTERNAL";
        }

        if ("CUSTOMER".equals(uploaderType)) {
            if ("INTERNAL".equals(visibility) || "INTERNAL_ONLY".equals(visibility)) {
                throw new BadRequestException("Customers can only upload PUBLIC attachments");
            }
            if (noteId != null && !noteId.isBlank()) {
                throw new BadRequestException("Customers cannot associate attachments with internal notes");
            }
            visibility = "PUBLIC";
        } else {
            // Support Agent / Admin
            if (noteId != null && !noteId.isBlank()) {
                // Attachments to internal notes MUST be INTERNAL
                visibility = "INTERNAL";
            }
        }

        // 5. Store file securely
        String originalFilename = file.getOriginalFilename() != null ? file.getOriginalFilename() : "attachment.bin";
        String sanitizedFilename = sanitizeFilename(originalFilename);
        String mediaType = resolveMediaType(file.getContentType(), originalFilename);
        byte[] fileBytes;
        try {
            fileBytes = file.getBytes();
        } catch (IOException e) {
            log.error("Failed to read upload file bytes for ticket {}", ticketReference, e);
            throw new BadRequestException("Could not read uploaded attachment file content");
        }

        String attachmentId = "ATT-" + UUID.randomUUID().toString().replace("-", "").substring(0, 12).toUpperCase();
        String storageKey = storageService.storeAttachment(ticketReference, attachmentId, sanitizedFilename, fileBytes, mediaType);
        String checksum = storageService.calculateSha256(fileBytes);

        String conversationId = "CONV-" + ticket.getPublicReference();

        // 6. Security Scanning Pipeline Execution
        AttachmentValidationPipeline.PipelineResult pipeResult;
        if (validationPipeline != null) {
            pipeResult = validationPipeline.processAttachment(attachmentId, originalFilename, mediaType, fileBytes, checksum);
        } else {
            pipeResult = new AttachmentValidationPipeline.PipelineResult(
                    "SCAN_FAILED", "FAILED", "ERROR", "NONE", "Scanner unavailable; attachment blocked", "Scanning is required before download", false, null, 0
            );
        }
        if (pipeResult == null) {
            storageService.deleteAttachment(storageKey);
            throw new IllegalStateException("Attachment validation returned no result; upload was blocked");
        }

        String finalStatus = pipeResult.status();
        boolean canDownload = pipeResult.isDownloadable();

        // 7. Build DTO and persist
        SupportAttachmentDto dto = SupportAttachmentDto.builder()
                .attachmentId(attachmentId)
                .ticketReference(ticket.getPublicReference())
                .conversationId(conversationId)
                .messageId(messageId != null && !messageId.isBlank() ? messageId.trim() : null)
                .noteId(noteId != null && !noteId.isBlank() ? noteId.trim() : null)
                .uploaderUserId(callerUserId)
                .uploaderEmail(uploaderEmail)
                .uploaderName(uploaderName)
                .uploaderRole(uploaderRole)
                .uploaderType(uploaderType)
                .companyId(ticket.getCompanyId() != null ? ticket.getCompanyId() : "GLOBAL")
                .originalFilename(originalFilename)
                .sanitizedFilename(sanitizedFilename)
                .mediaType(mediaType)
                .fileSize((long) fileBytes.length)
                .visibility(visibility)
                .status(finalStatus)
                .validationStatus(pipeResult.validationStatus())
                .scanStatus(pipeResult.scanStatus())
                .scannedAt(Instant.now())
                .scannerName(pipeResult.scannerName())
                .scanDetails(pipeResult.scanDetails())
                .quarantineReason(pipeResult.quarantineReason())
                .sensitiveDataDetected(pipeResult.sensitiveDataDetected())
                .sensitiveDataCategory(pipeResult.sensitiveDataCategory())
                .scanAttemptCount(1)
                .downloadUrl("/api/v1/support/attachments/" + attachmentId + "/download")
                .canDownload(canDownload)
                .sha256Checksum(checksum)
                .createdAt(Instant.now())
                .updatedAt(Instant.now())
                .build();

        // Module 40: Retention Policy & Evidence Integration
        if (evidenceRetentionService != null) {
            try {
                SupportRetentionPolicyDto pol = evidenceRetentionService.resolvePolicyForAttachment(dto);
                dto.setRetentionPolicyId(pol.getPolicyId());
                dto.setRetentionDeadline(dto.getCreatedAt().plus(pol.getRetentionDays(), ChronoUnit.DAYS));
                evidenceRetentionService.registerAttachment(dto);

                evidenceRetentionService.recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(attachmentId)
                        .ticketReference(ticket.getPublicReference())
                        .contentVersion(1)
                        .eventType("ATTACHMENT_UPLOADED")
                        .actorType(uploaderType)
                        .actorUserId(callerUserId)
                        .actorEmail(uploaderEmail)
                        .actorName(uploaderName)
                        .actorRole(uploaderRole)
                        .expectedChecksum(checksum)
                        .retentionPolicyId(pol.getPolicyId())
                        .retentionDeadline(dto.getRetentionDeadline())
                        .outcome("SUCCESS")
                        .details(String.format("Uploaded %s (%d bytes)", originalFilename, fileBytes.length))
                        .build());

                String releaseEvent = "AVAILABLE".equals(finalStatus) ? "ATTACHMENT_RELEASED" : ("QUARANTINED".equals(finalStatus) ? "ATTACHMENT_QUARANTINED" : "ATTACHMENT_REJECTED");
                evidenceRetentionService.recordEvidence(SupportAttachmentEvidenceDto.builder()
                        .attachmentId(attachmentId)
                        .ticketReference(ticket.getPublicReference())
                        .contentVersion(1)
                        .eventType(releaseEvent)
                        .actorType("SYSTEM")
                        .expectedChecksum(checksum)
                        .outcome("AVAILABLE".equals(finalStatus) ? "SUCCESS" : "BLOCKED")
                        .details(String.format("Security scan status: %s, validation: %s", pipeResult.scanStatus(), pipeResult.validationStatus()))
                        .build());
            } catch (Exception ex) {
                log.debug("Evidence retention registration skipped: {}", ex.getMessage());
            }
        }

        try {
            attachmentRepository.saveAndFlush(mapDtoToEntity(dto, storageKey));
        } catch (RuntimeException persistenceFailure) {
            storageService.deleteAttachment(storageKey);
            throw persistenceFailure;
        }
        // 8. Audit timeline logging
        try {
            String activityType = "ATTACHMENT_UPLOADED";
            if ("QUARANTINED".equals(finalStatus)) {
                activityType = "ATTACHMENT_QUARANTINED";
            } else if ("SCAN_FAILED".equals(finalStatus) || "REJECTED".equals(finalStatus)) {
                activityType = "ATTACHMENT_SCAN_FAILED";
            }

            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .ticketId(ticket.getId())
                    .publicReference(ticket.getPublicReference())
                    .activityType(activityType)
                    .summary(String.format("Attachment %s (%s) %s by %s [%s]",
                            originalFilename,
                            visibility,
                            "QUARANTINED".equals(finalStatus) ? "quarantined" : ("AVAILABLE".equals(finalStatus) ? "uploaded" : "blocked pending review"),
                            uploaderName,
                            pipeResult.scanStatus()))
                    .description(String.format("Attachment ID: %s, Size: %d bytes, Checksum: %s, Scanner: %s, Details: %s",
                            attachmentId, fileBytes.length, checksum, pipeResult.scannerName(), pipeResult.scanDetails()))
                    .actorUserId(callerUserId)
                    .actorEmail(uploaderEmail)
                    .actorDisplayName(uploaderName)
                    .actorType(uploaderType)
                    .visibility("PUBLIC".equals(visibility) && "AVAILABLE".equals(finalStatus) ? "CUSTOMER_VISIBLE" : "INTERNAL_ONLY")
                    .createdAt(Instant.now())
                    .build());
        } catch (Exception e) {
            log.debug("Ticket history recording skipped: {}", e.getMessage());
        }

        return dto;
    }

    @Override
    public List<SupportAttachmentDto> getTicketAttachments(
            String ticketReference,
            String messageId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        validateTicketAndAccess(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);

        List<SupportAttachmentDto> list = attachmentRepository
                .findByTicketReferenceOrderByCreatedAtDesc(ticketReference.trim().toUpperCase())
                .stream().map(this::mapEntityToDto).collect(Collectors.toList());

        return list.stream()
                .filter(a -> {
                    // Non-support staff CANNOT see deleted, quarantined, or scan-failed attachments
                    if (!isSupportStaff) {
                        if (!isApprovedForDownload(a)) {
                            return false;
                        }
                        if (isInternalVisibility(a.getVisibility())) {
                            return false;
                        }
                    } else {
                        // Support staff can see quarantined or scan failed, but not DELETED
                        if ("DELETED".equalsIgnoreCase(a.getStatus())) {
                            return false;
                        }
                    }
                    return true;
                })
                .filter(a -> {
                    if (messageId != null && !messageId.isBlank()) {
                        return messageId.trim().equalsIgnoreCase(a.getMessageId());
                    }
                    return true;
                })
                .map(a -> copyWithDownloadState(a, isApprovedForDownload(a)))
                .collect(Collectors.toList());
    }

    @Override
    public SupportAttachmentDto getAttachmentMetadata(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        SupportAttachmentDto att = findAttachment(attachmentId);
        if (att == null) {
            throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
        }

        // Validate ticket access
        TicketDto ticket = validateTicketAndAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        // Strict customer visibility check: hide internal, quarantined, scan-failed, or deleted attachments completely
        if (!isSupportStaff) {
            if (isInternalVisibility(att.getVisibility()) || !isApprovedForDownload(att)) {
                throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
            }
        } else {
            if ("DELETED".equalsIgnoreCase(att.getStatus())) {
                throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
            }
        }

        boolean canDownload = isApprovedForDownload(att);
        return copyWithDownloadState(att, canDownload);
    }

    @Override
    public byte[] downloadAttachment(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        SupportAttachmentDto att = findAttachment(attachmentId);
        if (att == null) {
            throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
        }

        // Validate ticket access (Anti-IDOR)
        TicketDto ticket = validateTicketAndAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        // Customer download checks
        if (!isSupportStaff) {
            if (isInternalVisibility(att.getVisibility())) {
                log.warn("Blocked customer {} from downloading internal attachment {}", callerUserId, attachmentId);
                throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
            }
            if ("QUARANTINED".equalsIgnoreCase(att.getStatus()) || "REJECTED".equalsIgnoreCase(att.getStatus()) || "SCAN_FAILED".equalsIgnoreCase(att.getStatus())) {
                log.warn("Blocked customer {} from downloading quarantined/unverified attachment {}", callerUserId, attachmentId);
                throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
            }
        } else {
            // Support staff download checks
            if ("QUARANTINED".equalsIgnoreCase(att.getStatus())) {
                log.warn("Blocked staff {} from downloading quarantined attachment {}", callerUserId, attachmentId);
                throw new AccessDeniedException("Attachment " + attachmentId + " has been quarantined by security policy and cannot be downloaded");
            }
            if ("SCAN_FAILED".equalsIgnoreCase(att.getStatus())) {
                throw new BadRequestException("Attachment " + attachmentId + " scan failed; file remains unavailable");
            }
        }

        // Verify lifecycle state for both customer and staff (e.g. DELETED or PENDING)
        if (!"AVAILABLE".equalsIgnoreCase(att.getStatus())) {
            throw new BadRequestException("Attachment is not in a downloadable state: " + att.getStatus());
        }

        // Double check scanStatus is CLEAN
        if (!isApprovedForDownload(att)) {
            throw new BadRequestException("Attachment validation and malware scan are not both approved");
        }

        // Look up storage key from memory or entity
        String storageKey = attachmentRepository.findByAttachmentId(attachmentId)
                .map(SupportAttachmentEntity::getStorageKey)
                .orElseThrow(() -> new ResourceNotFoundException("SupportAttachment", "id", attachmentId));

        if (!storageService.exists(storageKey)) {
            log.error("Attachment file missing on storage for key: {}", storageKey);
            throw new ResourceNotFoundException("Attachment file not found in storage");
        }

        byte[] content = storageService.retrieveAttachment(storageKey);

        // Module 40: Cryptographic Content Integrity Verification (SHA-256)
        if (att.getSha256Checksum() != null && !att.getSha256Checksum().isBlank()) {
            String actualSha256 = storageService.calculateSha256(content);
            if (!att.getSha256Checksum().equalsIgnoreCase(actualSha256)) {
                att.setIntegrityStatus("INTEGRITY_FAILED");
                att.setObservedChecksum(actualSha256);
                att.setStatus("INTEGRITY_FAILED");
                att.setCanDownload(false);
                if (attachmentRepository != null) {
                    attachmentRepository.findByAttachmentId(attachmentId).ifPresent(e -> {
                        e.setIntegrityStatus("INTEGRITY_FAILED");
                        e.setObservedChecksum(actualSha256);
                        e.setStatus("INTEGRITY_FAILED");
                        attachmentRepository.save(e);
                    });
                }
                if (evidenceRetentionService != null) {
                    evidenceRetentionService.recordEvidence(SupportAttachmentEvidenceDto.builder()
                            .attachmentId(attachmentId)
                            .ticketReference(att.getTicketReference())
                            .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                            .eventType("INTEGRITY_MISMATCH")
                            .actorType(isSupportStaff ? "AGENT" : "USER")
                            .actorUserId(callerUserId)
                            .actorEmail(callerEmail)
                            .expectedChecksum(att.getSha256Checksum())
                            .observedChecksum(actualSha256)
                            .outcome("FAILURE")
                            .details("Download blocked: cryptographic SHA-256 mismatch detected")
                            .build());
                }
                log.error("Integrity check failed during download for {}: expected {}, got {}",
                        attachmentId, att.getSha256Checksum(), actualSha256);
                throw new BadRequestException("Attachment cryptographic checksum mismatch; file access blocked");
            } else {
                att.setIntegrityStatus("VERIFIED");
                att.setIntegrityVerifiedAt(Instant.now());
                if (evidenceRetentionService != null) {
                    evidenceRetentionService.recordEvidence(SupportAttachmentEvidenceDto.builder()
                            .attachmentId(attachmentId)
                            .ticketReference(att.getTicketReference())
                            .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                            .eventType("ATTACHMENT_DOWNLOADED")
                            .actorType(isSupportStaff ? "AGENT" : "USER")
                            .actorUserId(callerUserId)
                            .actorEmail(callerEmail)
                            .expectedChecksum(att.getSha256Checksum())
                            .observedChecksum(actualSha256)
                            .outcome("SUCCESS")
                            .details("File downloaded and cryptographic SHA-256 verified")
                            .build());
                }
            }
        }

        return content;
    }

    @Override
    public SupportAttachmentDto deleteAttachment(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        SupportAttachmentDto att = findAttachment(attachmentId);
        if (att == null) {
            throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
        }

        validateTicketAndAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        // Check author or support staff
        boolean isAuthor = callerUserId != null && callerUserId.equals(att.getUploaderUserId());
        if (!isAuthor && !isSupportStaff) {
            throw new AccessDeniedException("Only the uploader or support personnel can delete this attachment");
        }

        // Module 40: Retention Hold Safeguard
        if (Boolean.TRUE.equals(att.getRetentionHold())) {
            throw new BadRequestException("Attachment " + attachmentId + " is protected by an active retention hold and cannot be deleted");
        }

        att.setStatus("DELETED");
        att.setCanDownload(false);
        att.setUpdatedAt(Instant.now());

        SupportAttachmentEntity storedAttachment = attachmentRepository.findByAttachmentId(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportAttachment", "id", attachmentId));
        storedAttachment.setStatus("DELETED");
        storedAttachment.setUpdatedAt(att.getUpdatedAt());
        attachmentRepository.saveAndFlush(storedAttachment);

        if (evidenceRetentionService != null) {
            evidenceRetentionService.recordEvidence(SupportAttachmentEvidenceDto.builder()
                    .attachmentId(attachmentId)
                    .ticketReference(att.getTicketReference())
                    .contentVersion(att.getContentVersion() != null ? att.getContentVersion() : 1)
                    .eventType("LOGICAL_DELETION_COMPLETED")
                    .actorType(isSupportStaff ? "AGENT" : "USER")
                    .actorUserId(callerUserId)
                    .actorEmail(callerEmail)
                    .outcome("SUCCESS")
                    .details("Attachment marked DELETED by " + (isSupportStaff ? "support staff" : "uploader") + "; physical purge follows retention policy")
                    .build());
        }

        return att;
    }

    @Override
    public AttachmentSummaryDto getTicketAttachmentSummary(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        validateTicketAndAccess(ticketReference, callerUserId, callerEmail, isSupportStaff, companyScope);

        List<SupportAttachmentDto> list = attachmentRepository
                .findByTicketReferenceOrderByCreatedAtDesc(ticketReference.trim().toUpperCase())
                .stream().map(this::mapEntityToDto).collect(Collectors.toList());

        int total = 0;
        int pub = 0;
        int priv = 0;
        long totalBytes = 0;

        for (SupportAttachmentDto a : list) {
            if (isApprovedForDownload(a)) {
                if (isInternalVisibility(a.getVisibility())) {
                    if (isSupportStaff) {
                        priv++;
                        total++;
                        totalBytes += a.getFileSize() != null ? a.getFileSize() : 0L;
                    }
                } else {
                    pub++;
                    total++;
                    totalBytes += a.getFileSize() != null ? a.getFileSize() : 0L;
                }
            }
        }

        return AttachmentSummaryDto.builder()
                .ticketReference(ticketReference.trim().toUpperCase())
                .totalCount(total)
                .publicCount(pub)
                .internalCount(isSupportStaff ? priv : 0)
                .totalSizeBytes(totalBytes)
                .build();
    }

    private TicketDto validateTicketAndAccess(
            String ticketReference,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        if (ticketReference == null || ticketReference.isBlank()) {
            throw new BadRequestException("Ticket reference is required");
        }
        if (callerUserId == null || callerEmail == null || callerEmail.isBlank()) {
            throw new AccessDeniedException("A persisted authenticated user is required to access support attachments");
        }

        String normRef = ticketReference.trim().toUpperCase();
        TicketDto ticket = supportTicketService.findTicketByReference(normRef)
                .orElseThrow(() -> new ResourceNotFoundException("SupportTicket", "reference", ticketReference));

        // Anti-IDOR Authorization Check:
        boolean isOwner = (callerUserId != null && callerUserId.equals(ticket.getRequesterUserId()))
                || (callerEmail != null && callerEmail.equalsIgnoreCase(ticket.getRequesterEmail()));

        boolean hasScope = false;
        if (isSupportStaff) {
            if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
                hasScope = true;
            } else if (ticket.getCompanyId() != null && companyScope.equalsIgnoreCase(ticket.getCompanyId())) {
                hasScope = true;
            }
        }

        if (!isOwner && !hasScope) {
            log.warn("Blocked unauthorized attachment access for ticket {} by user {}", ticketReference, callerUserId);
            // ResourceNotFoundException prevents enumerating ticket references across tenants
            throw new ResourceNotFoundException("SupportTicket", "reference", ticketReference);
        }

        return ticket;
    }

    private void validateUploadFile(MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("Attachment file cannot be empty");
        }

        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new BadRequestException(String.format(
                    "Attachment file size (%d bytes) exceeds maximum permitted limit of 10MB", file.getSize()));
        }

        String originalFilename = file.getOriginalFilename();
        if (originalFilename == null || originalFilename.isBlank()) {
            throw new BadRequestException("Attachment filename is required");
        }

        if (originalFilename.length() > 255) {
            throw new BadRequestException("Attachment filename exceeds 255 characters limit");
        }

        if (originalFilename.contains("\0") || originalFilename.contains("..") || originalFilename.contains("/") || originalFilename.contains("\\")) {
            throw new BadRequestException("Invalid characters or path traversal sequence in filename");
        }

        String ext = extractExtension(originalFilename);
        if (ext.isBlank() || PROHIBITED_EXTENSIONS.contains(ext) || !ALLOWED_EXTENSIONS.contains(ext)) {
            throw new BadRequestException("File type '." + ext + "' is not permitted. Allowed extensions: " + String.join(", ", ALLOWED_EXTENSIONS));
        }
    }

    private String extractExtension(String filename) {
        if (filename == null || !filename.contains(".")) {
            return "";
        }
        return filename.substring(filename.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT);
    }

    private String sanitizeFilename(String filename) {
        if (filename == null || filename.isBlank()) {
            return "attachment.bin";
        }
        return filename.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String resolveMediaType(String declaredContentType, String filename) {
        // Client supplied Content-Type is untrusted; derive the response type from the validated extension.
        String ext = extractExtension(filename);
        return switch (ext) {
            case "png" -> "image/png";
            case "jpg", "jpeg" -> "image/jpeg";
            case "gif" -> "image/gif";
            case "webp" -> "image/webp";
            case "pdf" -> "application/pdf";
            case "txt" -> "text/plain";
            case "csv" -> "text/csv";
            case "docx" -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document";
            case "xlsx" -> "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";
            case "json" -> "application/json";
            default -> "application/octet-stream";
        };
    }

    private boolean isApprovedForDownload(SupportAttachmentDto attachment) {
        return attachment != null
                && "AVAILABLE".equalsIgnoreCase(attachment.getStatus())
                && "PASSED".equalsIgnoreCase(attachment.getValidationStatus())
                && "CLEAN".equalsIgnoreCase(attachment.getScanStatus());
    }

    private boolean isInternalVisibility(String visibility) {
        return "INTERNAL".equalsIgnoreCase(visibility) || "INTERNAL_ONLY".equalsIgnoreCase(visibility);
    }

    @Override
    public SupportAttachmentDto rescanAttachment(
            String attachmentId,
            Long callerUserId,
            String callerEmail,
            boolean isSupportStaff,
            String companyScope) {

        if (!isSupportStaff) {
            throw new AccessDeniedException("Only authorized support personnel can trigger attachment rescans");
        }

        SupportAttachmentDto att = findAttachment(attachmentId);
        if (att == null) {
            throw new ResourceNotFoundException("SupportAttachment", "id", attachmentId);
        }

        TicketDto ticket = validateTicketAndAccess(att.getTicketReference(), callerUserId, callerEmail, isSupportStaff, companyScope);

        if ("DELETED".equalsIgnoreCase(att.getStatus())) {
            throw new BadRequestException("Cannot rescan deleted attachment");
        }

        String storageKey = attachmentRepository.findByAttachmentId(attachmentId)
                .map(SupportAttachmentEntity::getStorageKey)
                .orElseThrow(() -> new ResourceNotFoundException("SupportAttachment", "id", attachmentId));

        if (!storageService.exists(storageKey)) {
            throw new ResourceNotFoundException("Attachment file not found in storage");
        }

        byte[] content = storageService.retrieveAttachment(storageKey);
        String checksum = storageService.calculateSha256(content);

        AttachmentValidationPipeline.PipelineResult pipeResult;
        if (validationPipeline != null) {
            pipeResult = validationPipeline.processAttachment(attachmentId, att.getOriginalFilename(), att.getMediaType(), content, checksum);
        } else {
            pipeResult = new AttachmentValidationPipeline.PipelineResult(
                    "SCAN_FAILED", "FAILED", "ERROR", "BYPASS", "Scanner not configured; attachment remains blocked", "Scanning is required before download", false, null, 0
            );
        }
        if (pipeResult == null) {
            throw new IllegalStateException("Attachment validation returned no result; scan remains blocked");
        }

        int nextAttempt = (att.getScanAttemptCount() != null ? att.getScanAttemptCount() : 1) + 1;

        att.setStatus(pipeResult.status());
        att.setValidationStatus(pipeResult.validationStatus());
        att.setScanStatus(pipeResult.scanStatus());
        att.setScannerName(pipeResult.scannerName());
        att.setScanDetails(pipeResult.scanDetails());
        att.setQuarantineReason(pipeResult.quarantineReason());
        att.setSensitiveDataDetected(pipeResult.sensitiveDataDetected());
        att.setSensitiveDataCategory(pipeResult.sensitiveDataCategory());
        att.setScanAttemptCount(nextAttempt);
        att.setScannedAt(Instant.now());
        att.setCanDownload(pipeResult.isDownloadable());
        att.setUpdatedAt(Instant.now());

        SupportAttachmentEntity storedAttachment = attachmentRepository.findByAttachmentId(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("SupportAttachment", "id", attachmentId));
        storedAttachment.setStatus(pipeResult.status());
        storedAttachment.setValidationStatus(pipeResult.validationStatus());
        storedAttachment.setScanStatus(pipeResult.scanStatus());
        storedAttachment.setScannerName(pipeResult.scannerName());
        storedAttachment.setScanDetails(pipeResult.scanDetails());
        storedAttachment.setQuarantineReason(pipeResult.quarantineReason());
        storedAttachment.setSensitiveDataDetected(pipeResult.sensitiveDataDetected());
        storedAttachment.setSensitiveDataCategory(pipeResult.sensitiveDataCategory());
        storedAttachment.setScanAttemptCount(nextAttempt);
        storedAttachment.setScannedAt(att.getScannedAt());
        storedAttachment.setUpdatedAt(att.getUpdatedAt());
        attachmentRepository.saveAndFlush(storedAttachment);

        try {
            ticketHistoryService.recordActivity(TicketHistoryRecordDto.builder()
                    .ticketId(ticket.getId())
                    .publicReference(att.getTicketReference())
                    .activityType("ATTACHMENT_RESCANNED")
                    .summary(String.format("Attachment %s rescanned: outcome is %s (%s)", att.getOriginalFilename(), pipeResult.scanStatus(), pipeResult.status()))
                    .description(String.format("Attachment ID: %s, Scanner: %s, Details: %s, Attempt: %d", attachmentId, pipeResult.scannerName(), pipeResult.scanDetails(), nextAttempt))
                    .actorUserId(callerUserId)
                    .actorEmail(callerEmail)
                    .actorDisplayName("Support Staff")
                    .actorType("AGENT")
                    .visibility("INTERNAL_ONLY")
                    .createdAt(Instant.now())
                    .build());
        } catch (Exception e) {
            log.debug("Ticket history recording skipped: {}", e.getMessage());
        }

        return att;
    }

    private SupportAttachmentEntity mapDtoToEntity(SupportAttachmentDto dto, String storageKey) {
        return SupportAttachmentEntity.builder()
                .attachmentId(dto.getAttachmentId())
                .ticketReference(dto.getTicketReference())
                .conversationId(dto.getConversationId())
                .messageId(dto.getMessageId())
                .noteId(dto.getNoteId())
                .uploaderUserId(dto.getUploaderUserId())
                .uploaderEmail(dto.getUploaderEmail())
                .uploaderName(dto.getUploaderName())
                .uploaderRole(dto.getUploaderRole())
                .uploaderType(dto.getUploaderType())
                .companyId(dto.getCompanyId())
                .originalFilename(dto.getOriginalFilename())
                .sanitizedFilename(dto.getSanitizedFilename())
                .mediaType(dto.getMediaType())
                .fileSize(dto.getFileSize())
                .storageKey(storageKey)
                .storageProvider("LOCAL_FILESYSTEM")
                .visibility(dto.getVisibility())
                .status(dto.getStatus())
                .validationStatus(dto.getValidationStatus() != null ? dto.getValidationStatus() : "PASSED")
                .scanStatus(dto.getScanStatus() != null ? dto.getScanStatus() : "CLEAN")
                .scannedAt(dto.getScannedAt() != null ? dto.getScannedAt() : Instant.now())
                .scannerName(dto.getScannerName())
                .scanDetails(dto.getScanDetails())
                .quarantineReason(dto.getQuarantineReason())
                .sensitiveDataDetected(dto.getSensitiveDataDetected() != null ? dto.getSensitiveDataDetected() : false)
                .sensitiveDataCategory(dto.getSensitiveDataCategory())
                .scanAttemptCount(dto.getScanAttemptCount() != null ? dto.getScanAttemptCount() : 1)
                .sha256Checksum(dto.getSha256Checksum())
                .contentVersion(dto.getContentVersion() != null ? dto.getContentVersion() : 1)
                .integrityStatus(dto.getIntegrityStatus() != null ? dto.getIntegrityStatus() : "UNVERIFIED")
                .integrityVerifiedAt(dto.getIntegrityVerifiedAt())
                .observedChecksum(dto.getObservedChecksum())
                .retentionPolicyId(dto.getRetentionPolicyId())
                .retentionDeadline(dto.getRetentionDeadline())
                .retentionHold(Boolean.TRUE.equals(dto.getRetentionHold()))
                .retentionHoldReason(dto.getRetentionHoldReason())
                .retentionHoldByUserId(dto.getRetentionHoldByUserId())
                .retentionHoldAt(dto.getRetentionHoldAt())
                .createdAt(dto.getCreatedAt() != null ? dto.getCreatedAt() : Instant.now())
                .updatedAt(dto.getUpdatedAt() != null ? dto.getUpdatedAt() : Instant.now())
                .version(1L)
                .build();
    }

    private SupportAttachmentDto findAttachment(String attachmentId) {
        if (attachmentId == null || attachmentId.isBlank()) return null;
        return attachmentRepository.findByAttachmentId(attachmentId)
                .map(this::mapEntityToDto)
                .orElse(null);
    }

    private SupportAttachmentDto mapEntityToDto(SupportAttachmentEntity entity) {
        return SupportAttachmentDto.builder()
                .attachmentId(entity.getAttachmentId())
                .ticketReference(entity.getTicketReference())
                .conversationId(entity.getConversationId())
                .messageId(entity.getMessageId())
                .noteId(entity.getNoteId())
                .uploaderUserId(entity.getUploaderUserId())
                .uploaderEmail(entity.getUploaderEmail())
                .uploaderName(entity.getUploaderName())
                .uploaderRole(entity.getUploaderRole())
                .uploaderType(entity.getUploaderType())
                .companyId(entity.getCompanyId())
                .originalFilename(entity.getOriginalFilename())
                .sanitizedFilename(entity.getSanitizedFilename())
                .mediaType(entity.getMediaType())
                .fileSize(entity.getFileSize())
                .visibility(entity.getVisibility())
                .status(entity.getStatus())
                .validationStatus(entity.getValidationStatus())
                .scanStatus(entity.getScanStatus())
                .scannedAt(entity.getScannedAt())
                .scannerName(entity.getScannerName())
                .scanDetails(entity.getScanDetails())
                .quarantineReason(entity.getQuarantineReason())
                .sensitiveDataDetected(entity.getSensitiveDataDetected())
                .sensitiveDataCategory(entity.getSensitiveDataCategory())
                .scanAttemptCount(entity.getScanAttemptCount())
                .downloadUrl("/api/v1/support/attachments/" + entity.getAttachmentId() + "/download")
                .canDownload(isApprovedForDownload(SupportAttachmentDto.builder()
                        .status(entity.getStatus())
                        .validationStatus(entity.getValidationStatus())
                        .scanStatus(entity.getScanStatus())
                        .build()))
                .sha256Checksum(entity.getSha256Checksum())
                .contentVersion(entity.getContentVersion())
                .integrityStatus(entity.getIntegrityStatus())
                .integrityVerifiedAt(entity.getIntegrityVerifiedAt())
                .observedChecksum(entity.getObservedChecksum())
                .retentionPolicyId(entity.getRetentionPolicyId())
                .retentionDeadline(entity.getRetentionDeadline())
                .retentionHold(entity.getRetentionHold())
                .retentionHoldReason(entity.getRetentionHoldReason())
                .retentionHoldByUserId(entity.getRetentionHoldByUserId())
                .retentionHoldAt(entity.getRetentionHoldAt())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private SupportAttachmentDto copyWithDownloadState(SupportAttachmentDto src, boolean canDownload) {
        return SupportAttachmentDto.builder()
                .attachmentId(src.getAttachmentId())
                .ticketReference(src.getTicketReference())
                .conversationId(src.getConversationId())
                .messageId(src.getMessageId())
                .noteId(src.getNoteId())
                .uploaderUserId(src.getUploaderUserId())
                .uploaderEmail(src.getUploaderEmail())
                .uploaderName(src.getUploaderName())
                .uploaderRole(src.getUploaderRole())
                .uploaderType(src.getUploaderType())
                .companyId(src.getCompanyId())
                .originalFilename(src.getOriginalFilename())
                .sanitizedFilename(src.getSanitizedFilename())
                .mediaType(src.getMediaType())
                .fileSize(src.getFileSize())
                .visibility(src.getVisibility())
                .status(src.getStatus())
                .validationStatus(src.getValidationStatus())
                .scanStatus(src.getScanStatus())
                .scannedAt(src.getScannedAt())
                .scannerName(src.getScannerName())
                .scanDetails(src.getScanDetails())
                .quarantineReason(src.getQuarantineReason())
                .sensitiveDataDetected(src.getSensitiveDataDetected())
                .sensitiveDataCategory(src.getSensitiveDataCategory())
                .scanAttemptCount(src.getScanAttemptCount())
                .downloadUrl(src.getDownloadUrl())
                .canDownload(canDownload)
                .sha256Checksum(src.getSha256Checksum())
                .contentVersion(src.getContentVersion())
                .integrityStatus(src.getIntegrityStatus())
                .integrityVerifiedAt(src.getIntegrityVerifiedAt())
                .observedChecksum(src.getObservedChecksum())
                .retentionPolicyId(src.getRetentionPolicyId())
                .retentionDeadline(src.getRetentionDeadline())
                .retentionHold(src.getRetentionHold())
                .retentionHoldReason(src.getRetentionHoldReason())
                .retentionHoldByUserId(src.getRetentionHoldByUserId())
                .retentionHoldAt(src.getRetentionHoldAt())
                .createdAt(src.getCreatedAt())
                .updatedAt(src.getUpdatedAt())
                .build();
    }
}

