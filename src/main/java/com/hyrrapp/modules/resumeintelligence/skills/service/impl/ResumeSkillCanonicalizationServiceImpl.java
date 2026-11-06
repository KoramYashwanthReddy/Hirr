package com.hyrrapp.modules.resumeintelligence.skills.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.user.entity.UserDocument;
import com.hyrrapp.modules.user.repository.UserDocumentRepository;
import com.hyrrapp.modules.resumeintelligence.layout.dto.LayoutAdaptationResultDto;
import com.hyrrapp.modules.resumeintelligence.layout.service.ResumeFormatCompatibilityService;
import com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedQualificationsProfile;
import com.hyrrapp.modules.resumeintelligence.qualifications.service.ResumeQualificationsExtractionService;
import com.hyrrapp.modules.resumeintelligence.section.dto.RecognizedSectionDto;
import com.hyrrapp.modules.resumeintelligence.section.dto.SectionRecognitionResultDto;
import com.hyrrapp.modules.resumeintelligence.section.model.RecognizedSection;
import com.hyrrapp.modules.resumeintelligence.section.service.ResumeSectionRecognitionService;
import com.hyrrapp.modules.resumeintelligence.skills.dto.AmbiguousSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.CanonicalSkillMatchDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.ResumeSkillCanonicalizationProfileDto;
import com.hyrrapp.modules.resumeintelligence.skills.dto.UnrecognizedSkillTermDto;
import com.hyrrapp.modules.resumeintelligence.skills.engine.ResumeSkillCanonicalizationEngine;
import com.hyrrapp.modules.resumeintelligence.skills.entity.ResumeSkillCanonicalizationEntity;
import com.hyrrapp.modules.resumeintelligence.skills.model.AmbiguousSkillMatch;
import com.hyrrapp.modules.resumeintelligence.skills.model.CanonicalSkillMatch;
import com.hyrrapp.modules.resumeintelligence.skills.model.ResumeSkillCanonicalizationProfile;
import com.hyrrapp.modules.resumeintelligence.skills.model.UnrecognizedSkillTerm;
import com.hyrrapp.modules.resumeintelligence.skills.repository.ResumeSkillCanonicalizationRepository;
import com.hyrrapp.modules.resumeintelligence.skills.service.ResumeSkillCanonicalizationService;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeParsingResultEntity;
import com.hyrrapp.modules.resumeintelligence.versioning.entity.ResumeVersion;
import com.hyrrapp.modules.resumeintelligence.versioning.enums.ParsingStatus;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeParsingResultRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.repository.ResumeVersionRepository;
import com.hyrrapp.modules.resumeintelligence.versioning.service.ResumeVersionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@Slf4j
@RequiredArgsConstructor
public class ResumeSkillCanonicalizationServiceImpl implements ResumeSkillCanonicalizationService {

    private final UserRepository userRepository;
    private final UserDocumentRepository documentRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeVersionService resumeVersionService;
    private final ResumeFormatCompatibilityService layoutService;
    private final ResumeSectionRecognitionService sectionRecognitionService;
    private final org.springframework.beans.factory.ObjectProvider<ResumeQualificationsExtractionService> qualificationsServiceProvider;
    private final ResumeSkillCanonicalizationEngine canonicalizationEngine;
    private final ResumeSkillCanonicalizationRepository skillCanonicalizationRepository;
    private final ResumeParsingResultRepository parsingResultRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional
    public ResumeSkillCanonicalizationProfileDto canonicalizeSkills(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        // Security check: Must not be infected or quarantined
        if (doc.getScanStatus() != null) {
            String status = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (status.contains("INFECTED") || status.contains("QUARANTINED")) {
                throw new BadRequestException("Document " + documentId + " cannot be processed due to scan status: " + doc.getScanStatus());
            }
        }

        // 1. Get or create active resume version
        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // 2. Fetch adapted text (Module 05)
        String adaptedText = "";
        try {
            LayoutAdaptationResultDto layout = layoutService.getLayoutForDocument(principal, doc.getId());
            if (layout != null && layout.getAdaptedText() != null) {
                adaptedText = layout.getAdaptedText();
            }
        } catch (Exception e) {
            log.warn("Could not retrieve adapted layout text for doc {}: {}", doc.getId(), e.getMessage());
        }

        // 3. Fetch recognized sections (Module 06)
        List<RecognizedSection> recognizedSections = Collections.emptyList();
        try {
            SectionRecognitionResultDto secDto = sectionRecognitionService.getSectionsForDocument(principal, doc.getId());
            if (secDto != null && secDto.getSections() != null) {
                recognizedSections = secDto.getSections().stream()
                        .map(this::mapDtoToSection)
                        .collect(Collectors.toList());
            }
        } catch (Exception e) {
            log.warn("Could not retrieve recognized sections for doc {}: {}", doc.getId(), e.getMessage());
        }

        // 4. Fetch extracted project qualifications (Module 09) if available
        ExtractedQualificationsProfile qualificationsProfile = null;
        try {
            ResumeQualificationsExtractionService qualService = qualificationsServiceProvider.getIfAvailable();
            if (qualService != null) {
                var qualDto = qualService.getQualificationsForDocument(principal, doc.getId());
                if (qualDto != null && qualDto.getProjects() != null) {
                    qualificationsProfile = ExtractedQualificationsProfile.builder()
                            .projects(qualDto.getProjects().stream()
                                    .map(p -> com.hyrrapp.modules.resumeintelligence.qualifications.model.ExtractedProjectRecord.builder()
                                            .name(p.getName())
                                            .technologies(p.getTechnologies())
                                            .startLine(p.getStartLine())
                                            .build())
                                    .collect(Collectors.toList()))
                            .build();
                }
            }
        } catch (Exception e) {
            log.warn("Could not retrieve project qualifications for doc {}: {}", doc.getId(), e.getMessage());
        }

        // 5. Execute deterministic skill canonicalization
        ResumeSkillCanonicalizationProfile profile = canonicalizationEngine.canonicalizeSkills(
                adaptedText,
                recognizedSections,
                qualificationsProfile,
                doc.getId(),
                version.getId(),
                user.getId()
        );

        // 6. Persist or update in resume_skill_canonicalizations
        ResumeSkillCanonicalizationEntity entity = skillCanonicalizationRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeSkillCanonicalizationEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setStatus(profile.getStatus());
        entity.setStatusDisplay(profile.getStatus().getDisplayName());
        entity.setCanonicalSkillsCount(profile.getCanonicalSkills().size());
        entity.setAmbiguousSkillsCount(profile.getAmbiguousSkills().size());
        entity.setUnrecognizedSkillsCount(profile.getUnrecognizedSkills().size());
        entity.setCanonicalizedSkillsJson(serializeJson(profile.getCanonicalSkills()));
        entity.setAmbiguousSkillsJson(serializeJson(profile.getAmbiguousSkills()));
        entity.setUnrecognizedSkillsJson(serializeJson(profile.getUnrecognizedSkills()));
        entity.setWarnings(profile.getWarnings() != null && !profile.getWarnings().isEmpty()
                ? String.join(" | ", profile.getWarnings()) : null);
        entity.setDurationMs(profile.getDurationMs());
        entity.setExtractedAt(LocalDateTime.now());

        ResumeSkillCanonicalizationEntity saved = skillCanonicalizationRepository.save(entity);

        // 7. Synchronize with downstream resume_parsing_results contract
        syncWithParsingResult(version, user, saved);

        log.info("Persisted skills canonicalization for candidate [{}] document [{}] version [{}] with {} canonical, {} ambiguous, {} unrecognized",
                user.getId(), doc.getId(), version.getVersionNumber(),
                saved.getCanonicalSkillsCount(), saved.getAmbiguousSkillsCount(), saved.getUnrecognizedSkillsCount());

        return mapEntityToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeSkillCanonicalizationProfileDto getSkillsForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeSkillCanonicalizationEntity> existing = skillCanonicalizationRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return mapEntityToDto(existing.get());
        }

        // Lazy trigger
        return canonicalizeSkills(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeSkillCanonicalizationProfileDto getSkillsForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        findAuthorizedDocument(user, documentId);

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(documentId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version not found: v" + versionNumber));

        Optional<ResumeSkillCanonicalizationEntity> existing = skillCanonicalizationRepository.findByResumeVersionId(version.getId());
        return existing.map(this::mapEntityToDto)
                .orElseThrow(() -> new ResourceNotFoundException("Skill canonicalization not yet performed for version: v" + versionNumber));
    }

    private void syncWithParsingResult(ResumeVersion version, User user, ResumeSkillCanonicalizationEntity saved) {
        try {
            ResumeParsingResultEntity result = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .schemaVersion("v1")
                            .parserVersion("1.0.0")
                            .status(ParsingStatus.PENDING)
                            .build());

            String existingSections = result.getSectionsDetected();
            Set<String> secSet = new LinkedHashSet<>();
            if (existingSections != null && !existingSections.isBlank()) {
                secSet.addAll(Arrays.asList(existingSections.split(",")));
            }
            secSet.add("SKILLS");
            result.setSectionsDetected(String.join(",", secSet));

            if (result.getStatus() == ParsingStatus.PENDING) {
                result.setStatus(ParsingStatus.PARSED);
            }
            result.setParsedAt(LocalDateTime.now());
            parsingResultRepository.save(result);
        } catch (Exception e) {
            log.warn("Could not sync skill canonicalization with resume_parsing_results for version {}: {}",
                    version.getId(), e.getMessage());
        }
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("User is unauthenticated");
        }
        return userRepository.findById(principal.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + principal.getId()));
    }

    private UserDocument findAuthorizedDocument(User user, Long documentId) {
        UserDocument doc = documentRepository.findById(documentId)
                .orElseThrow(() -> new ResourceNotFoundException("Resume document not found with id: " + documentId));

        if (!doc.getUser().getId().equals(user.getId())) {
            log.warn("Access denied: User [{}] attempted to access resume [{}] belonging to [{}]",
                    user.getId(), documentId, doc.getUser().getId());
            throw new AccessDeniedException("You do not have permission to access document: " + documentId);
        }
        return doc;
    }

    private RecognizedSection mapDtoToSection(RecognizedSectionDto dto) {
        return RecognizedSection.builder()
                .orderIndex(dto.getOrderIndex())
                .sectionType(dto.getSectionType())
                .originalHeading(dto.getOriginalHeading())
                .normalizedHeading(dto.getNormalizedHeading())
                .content(dto.getContent())
                .lineCount(dto.getLineCount())
                .startLine(dto.getStartLine())
                .endLine(dto.getEndLine())
                .matchType(dto.getMatchType())
                .confidenceReason(dto.getConfidenceReason())
                .build();
    }

    private String serializeJson(Object obj) {
        if (obj == null) return null;
        try {
            return objectMapper.writeValueAsString(obj);
        } catch (Exception e) {
            log.warn("Failed to serialize skill canonicalization JSON: {}", e.getMessage());
            return null;
        }
    }

    private ResumeSkillCanonicalizationProfileDto mapEntityToDto(ResumeSkillCanonicalizationEntity entity) {
        List<CanonicalSkillMatchDto> canonicalDtos = Collections.emptyList();
        if (entity.getCanonicalizedSkillsJson() != null && !entity.getCanonicalizedSkillsJson().isBlank()) {
            try {
                canonicalDtos = objectMapper.readValue(entity.getCanonicalizedSkillsJson(), new TypeReference<List<CanonicalSkillMatchDto>>() {});
            } catch (Exception e) {
                log.warn("Failed to deserialize canonical skills JSON: {}", e.getMessage());
            }
        }

        List<AmbiguousSkillMatchDto> ambiguousDtos = Collections.emptyList();
        if (entity.getAmbiguousSkillsJson() != null && !entity.getAmbiguousSkillsJson().isBlank()) {
            try {
                ambiguousDtos = objectMapper.readValue(entity.getAmbiguousSkillsJson(), new TypeReference<List<AmbiguousSkillMatchDto>>() {});
            } catch (Exception e) {
                log.warn("Failed to deserialize ambiguous skills JSON: {}", e.getMessage());
            }
        }

        List<UnrecognizedSkillTermDto> unrecognizedDtos = Collections.emptyList();
        if (entity.getUnrecognizedSkillsJson() != null && !entity.getUnrecognizedSkillsJson().isBlank()) {
            try {
                unrecognizedDtos = objectMapper.readValue(entity.getUnrecognizedSkillsJson(), new TypeReference<List<UnrecognizedSkillTermDto>>() {});
            } catch (Exception e) {
                log.warn("Failed to deserialize unrecognized skills JSON: {}", e.getMessage());
            }
        }

        List<String> warningsList = Collections.emptyList();
        if (entity.getWarnings() != null && !entity.getWarnings().isBlank()) {
            warningsList = Arrays.asList(entity.getWarnings().split("\\s*\\|\\s*"));
        }

        return ResumeSkillCanonicalizationProfileDto.builder()
                .resumeVersionId(entity.getResumeVersion().getId())
                .documentId(entity.getDocument().getId())
                .candidateId(entity.getCandidate().getId())
                .status(entity.getStatus())
                .canonicalSkillsCount(entity.getCanonicalSkillsCount())
                .ambiguousSkillsCount(entity.getAmbiguousSkillsCount())
                .unrecognizedSkillsCount(entity.getUnrecognizedSkillsCount())
                .canonicalSkills(canonicalDtos)
                .ambiguousSkills(ambiguousDtos)
                .unrecognizedSkills(unrecognizedDtos)
                .warnings(warningsList)
                .durationMs(entity.getDurationMs())
                .extractedAt(entity.getExtractedAt())
                .build();
    }
}
