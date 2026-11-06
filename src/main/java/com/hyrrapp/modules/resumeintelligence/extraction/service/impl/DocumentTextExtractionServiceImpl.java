package com.hyrrapp.modules.resumeintelligence.extraction.service.impl;

import com.hyrrapp.common.event.EventEnvelope;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.automation.service.TransactionalOutboxService;
import com.hyrrapp.modules.resumeintelligence.extraction.config.ResumeExtractionProperties;
import com.hyrrapp.modules.resumeintelligence.extraction.extractor.DocumentFormatExtractor;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionDiagnostics;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionResult;
import com.hyrrapp.modules.resumeintelligence.extraction.model.ExtractionStatus;
import com.hyrrapp.modules.resumeintelligence.extraction.service.DocumentTextExtractionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.user.service.ProfileDocumentStorageService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Service implementation for deterministic resume document text extraction and normalization.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DocumentTextExtractionServiceImpl implements DocumentTextExtractionService {

    private final List<DocumentFormatExtractor> extractors;
    private final ResumeExtractionProperties properties;
    private final UserDocumentRepository userDocumentRepository;
    private final ProfileDocumentStorageService documentStorageService;
    private final UserRepository userRepository;
    private final ObjectProvider<TransactionalOutboxService> outboxServiceProvider;

    @org.springframework.beans.factory.annotation.Autowired(required = false)
    private com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService;

    public void setResumeVersionService(com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService resumeVersionService) {
        this.resumeVersionService = resumeVersionService;
    }

    // Concurrent in-memory store for active session extraction results
    private final Map<Long, ExtractionResult> extractionStore = new ConcurrentHashMap<>();

    @Override
    @Transactional
    public ExtractionResult extractResumeText(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        if (resumeId == null) {
            throw new BadRequestException("Resume ID is required for extraction");
        }

        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with ID: " + resumeId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to extract this resume");
        }

        // Security scan verification
        String scanStatus = doc.getScanStatus() != null ? doc.getScanStatus().toUpperCase() : "UNSCANNED";
        if ("INFECTED".equals(scanStatus) || "QUARANTINED".equals(scanStatus) || "SCAN_FAILED".equals(scanStatus)) {
            log.warn("Blocked text extraction on document ID {} due to security scan status [{}]", doc.getId(), scanStatus);
            throw new AccessDeniedException("This document is quarantined or failed security verification and cannot be extracted.");
        }

        byte[] bytes = documentStorageService.retrieveDocument(doc.getStorageReference());
        if (bytes == null || bytes.length == 0) {
            throw new ResourceNotFoundException("Resume document binary content could not be retrieved from storage");
        }

        ExtractionResult result = extractFromBytes(doc.getId(), user.getId(), doc.getOriginalFilename(), doc.getMimeType(), bytes);

        // Store result in-memory
        extractionStore.put(doc.getId(), result);

        // Persist extraction association to the resume version (Module 04 integration)
        if (resumeVersionService != null) {
            try {
                resumeVersionService.associateExtractionResult(user, doc.getId(), result);
            } catch (Exception ex) {
                log.warn("Failed to persist extraction result for document {}: {}", doc.getId(), ex.getMessage());
            }
        }

        // Emit outbox event if successful
        if (result.isSuccessful()) {
            publishOutboxEvent("candidate.resume.extracted", user.getId(), Map.of(
                    "documentId", doc.getId(),
                    "candidateId", user.getId(),
                    "status", result.getStatus().name(),
                    "characterCount", result.getNormalizedText() != null ? result.getNormalizedText().length() : 0,
                    "pageCount", result.getPages() != null ? result.getPages().size() : 1
            ));
        }

        return result;
    }

    @Override
    public ExtractionResult extractFromBytes(Long documentId, Long candidateId, String filename, String mimeType, byte[] bytes) {
        String ext = extractExtension(filename);
        DocumentFormatExtractor extractor = extractors.stream()
                .filter(e -> e.supports(ext, mimeType))
                .findFirst()
                .orElse(null);

        if (extractor == null) {
            log.warn("No extractor available for file [{}] with extension [{}] and MIME [{}]", filename, ext, mimeType);
            return ExtractionResult.builder()
                    .documentId(documentId)
                    .candidateId(candidateId)
                    .filename(filename)
                    .detectedFormat("UNKNOWN")
                    .status(ExtractionStatus.FAILED)
                    .rawText("")
                    .normalizedText("")
                    .pages(List.of())
                    .diagnostics(ExtractionDiagnostics.builder()
                            .extractionEngine("None")
                            .processingDurationMs(0)
                            .detectedEncoding("Unknown")
                            .warnings(List.of("Unsupported document format: " + ext))
                            .requiresOcr(false)
                            .pageCount(0)
                            .lineCount(0)
                            .wordCount(0)
                            .rawCharacterCount(0)
                            .normalizedCharacterCount(0)
                            .build())
                    .extractedAt(Instant.now())
                    .failureReason("Unsupported document format for text extraction: " + ext)
                    .retryEligible(false)
                    .build();
        }

        return extractor.extract(documentId, candidateId, filename, bytes, properties);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtractionResult getExtractionResult(UserPrincipal principal, Long resumeId) {
        User user = resolveUser(principal);
        UserDocument doc = userDocumentRepository.findById(resumeId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with ID: " + resumeId));

        if (!doc.getUser().getId().equals(user.getId())) {
            throw new AccessDeniedException("You do not have permission to access extraction results for this resume");
        }

        ExtractionResult cached = extractionStore.get(doc.getId());
        if (cached != null) {
            return cached;
        }

        // On-demand extraction if not yet cached
        return extractResumeText(principal, resumeId);
    }

    @Override
    @Transactional(readOnly = true)
    public String getNormalizedText(UserPrincipal principal, Long resumeId) {
        ExtractionResult result = getExtractionResult(principal, resumeId);
        return result != null && result.getNormalizedText() != null ? result.getNormalizedText() : "";
    }

    private String extractExtension(String filename) {
        if (filename == null) return "";
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(dot).toLowerCase(Locale.ROOT) : "";
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getUsername() == null) {
            throw new UnauthorizedException("Authentication required");
        }
        return userRepository.findByEmail(principal.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Candidate not found"));
    }

    private void publishOutboxEvent(String eventType, Long candidateId, Map<String, Object> payload) {
        try {
            TransactionalOutboxService outboxService = outboxServiceProvider.getIfAvailable();
            if (outboxService != null) {
                EventEnvelope envelope = EventEnvelope.builder()
                        .eventId(UUID.randomUUID().toString())
                        .eventType(eventType)
                        .aggregateType("CANDIDATE_RESUME_EXTRACTION")
                        .aggregateId(String.valueOf(candidateId))
                        .tenantId(null)
                        .correlationId(UUID.randomUUID().toString())
                        .payload(payload)
                        .occurredAt(Instant.now())
                        .build();
                outboxService.recordEnvelope(envelope);
            }
        } catch (Exception ex) {
            log.warn("Failed to publish outbox extraction event {}: {}", eventType, ex.getMessage());
        }
    }
}

