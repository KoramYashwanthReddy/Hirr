package com.hyrrapp.modules.resumeintelligence.contact.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.contact.dto.ExtractedContactProfileDto;
import com.hyrrapp.modules.resumeintelligence.contact.engine.ResumeContactExtractionEngine;
import com.hyrrapp.modules.resumeintelligence.contact.entity.ResumeContactExtractionEntity;
import com.hyrrapp.modules.resumeintelligence.contact.model.ExtractedContactProfile;
import com.hyrrapp.modules.resumeintelligence.contact.repository.ResumeContactExtractionRepository;
import com.hyrrapp.modules.resumeintelligence.contact.service.ResumeContactExtractionService;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeContactExtractionServiceImpl implements ResumeContactExtractionService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeContactExtractionRepository contactExtractionRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ResumeContactExtractionEngine extractionEngine;
    private final ResumeFormatCompatibilityService formatCompatibilityService;
    private final ResumeSectionRecognitionService sectionRecognitionService;
    private final ResumeVersionService resumeVersionService;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Override
    @Transactional
    public ExtractedContactProfileDto extractContact(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // 1. Get linearized adapted text from Module 05
        LayoutAdaptationResultDto layoutDto = formatCompatibilityService.getLayoutForDocument(principal, documentId);
        String adaptedText = layoutDto != null ? layoutDto.getAdaptedText() : null;

        // 2. Get recognized sections from Module 06
        List<RecognizedSection> recognizedSections = new ArrayList<>();
        try {
            SectionRecognitionResultDto sectionDto = sectionRecognitionService.getSectionsForDocument(principal, documentId);
            if (sectionDto != null && sectionDto.getSections() != null) {
                for (var s : sectionDto.getSections()) {
                    recognizedSections.add(RecognizedSection.builder()
                            .orderIndex(s.getOrderIndex())
                            .sectionType(s.getSectionType())
                            .originalHeading(s.getOriginalHeading())
                            .normalizedHeading(s.getNormalizedHeading())
                            .content(s.getContent())
                            .lineCount(s.getLineCount())
                            .startLine(s.getStartLine())
                            .endLine(s.getEndLine())
                            .matchType(s.getMatchType())
                            .build());
                }
            }
        } catch (Exception ex) {
            log.warn("Could not retrieve recognized sections for document {}: {}", documentId, ex.getMessage());
        }

        // 3. Execute deterministic contact extraction
        ExtractedContactProfile profile = extractionEngine.extractContactInfo(
                version.getId(),
                doc.getId(),
                user.getId(),
                adaptedText,
                recognizedSections
        );

        // 4. Persist or update in resume_contact_extractions
        ResumeContactExtractionEntity entity = contactExtractionRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeContactExtractionEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setFullName(profile.getFullName());
        entity.setFirstName(profile.getFirstName());
        entity.setLastName(profile.getLastName());
        entity.setPrimaryEmail(profile.getPrimaryEmail());
        entity.setAdditionalEmails(serializeJson(profile.getAdditionalEmails()));
        entity.setPrimaryPhone(profile.getPrimaryPhone());
        entity.setPhoneCountryCode(profile.getPhoneCountryCode());
        entity.setAdditionalPhones(serializeJson(profile.getAdditionalPhones()));
        entity.setCity(profile.getCity());
        entity.setStateOrRegion(profile.getStateOrRegion());
        entity.setCountry(profile.getCountry());
        entity.setPostalCode(profile.getPostalCode());
        entity.setFormattedLocation(profile.getFormattedLocation());
        entity.setLinkedinUrl(profile.getLinkedinUrl());
        entity.setGithubUrl(profile.getGithubUrl());
        entity.setPortfolioUrl(profile.getPortfolioUrl());
        entity.setWebsiteUrl(profile.getWebsiteUrl());
        entity.setAdditionalLinks(serializeJson(profile.getAdditionalLinks()));
        entity.setStatus(profile.getStatus());
        entity.setFieldsExtractedCount(profile.getFieldsExtractedCount());
        entity.setMissingFields(profile.getMissingFields() != null ? String.join(",", profile.getMissingFields()) : null);
        entity.setAmbiguousFields(profile.getAmbiguousFields() != null ? String.join(",", profile.getAmbiguousFields()) : null);
        entity.setEvidenceJson(serializeJson(profile.getFieldEvidence()));
        entity.setWarnings(profile.getWarnings() != null && !profile.getWarnings().isEmpty()
                ? String.join(" | ", profile.getWarnings()) : null);
        entity.setDurationMs(profile.getDurationMs());
        entity.setExtractedAt(LocalDateTime.now());

        ResumeContactExtractionEntity saved = contactExtractionRepository.save(entity);

        // 5. Synchronize with downstream resume_parsing_results contract
        syncWithParsingResult(version, user, saved);

        log.info("Persisted contact extraction for candidate [{}] document [{}] version [{}] with status [{}]",
                user.getId(), doc.getId(), version.getVersionNumber(), saved.getStatus());

        return ExtractedContactProfileDto.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtractedContactProfileDto getContactForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeContactExtractionEntity> existing = contactExtractionRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return ExtractedContactProfileDto.fromEntity(existing.get());
        }

        return extractContact(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ExtractedContactProfileDto getContactForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document: " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        ResumeContactExtractionEntity entity = contactExtractionRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Contact extraction has not yet been processed for version: " + versionNumber));

        return ExtractedContactProfileDto.fromEntity(entity);
    }

    private void syncWithParsingResult(ResumeVersion version, User user, ResumeContactExtractionEntity contactEntity) {
        try {
            ResumeParsingResultEntity parsing = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .parserVersion("1.0.0")
                            .schemaVersion("v1")
                            .build());

            parsing.setStatus(contactEntity.getFieldsExtractedCount() > 0 ? ParsingStatus.PARSED : ParsingStatus.PENDING);

            String payload = parsing.getStructuredPayload();
            if (payload == null || payload.isBlank() || payload.equals("{}")) {
                parsing.setStructuredPayload("{\"contact\":{\"name\":\"" + escape(contactEntity.getFullName()) +
                        "\",\"email\":\"" + escape(contactEntity.getPrimaryEmail()) +
                        "\",\"phone\":\"" + escape(contactEntity.getPrimaryPhone()) + "\"}}");
            }
            parsing.setParsedAt(LocalDateTime.now());
            parsingResultRepository.save(parsing);
        } catch (Exception ex) {
            log.warn("Failed to synchronize parsing result with contact extraction for version {}: {}",
                    version.getId(), ex.getMessage());
        }
    }

    private String serializeJson(Object object) {
        if (object == null) return "[]";
        try {
            return objectMapper.writeValueAsString(object);
        } catch (Exception ex) {
            return "[]";
        }
    }

    private String escape(String s) {
        if (s == null) return "";
        return s.replace("\"", "\\\"");
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access resume contact extraction");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new AccessDeniedException("Authenticated user not found in repository"));
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = userDocumentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume not found with id: " + documentId));

        if (!doc.getUser().getId().equals(user.getId())) {
            log.warn("Access denied: User [{}] attempted to access resume [{}] belonging to [{}]",
                    user.getId(), documentId, doc.getUser().getId());
            throw new AccessDeniedException("You do not have permission to access this resume");
        }

        if (Boolean.FALSE.equals(doc.getActive())) {
            throw new BadRequestException("Resume document is inactive or marked for deletion");
        }

        String scanStatus = doc.getScanStatus() != null ? doc.getScanStatus().toUpperCase() : "UNSCANNED";
        if ("INFECTED".equals(scanStatus) || "QUARANTINED".equals(scanStatus) || "SCAN_FAILED".equals(scanStatus)) {
            log.warn("Blocked contact extraction on document ID {} due to security scan status [{}]", documentId, scanStatus);
            throw new AccessDeniedException("This document is quarantined or failed security verification and cannot be processed.");
        }

        return doc;
    }
}

