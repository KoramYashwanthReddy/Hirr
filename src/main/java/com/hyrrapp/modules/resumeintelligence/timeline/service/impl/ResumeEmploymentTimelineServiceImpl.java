package com.hyrrapp.modules.resumeintelligence.timeline.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceProfileDto;
import com.hyrrapp.modules.resumeintelligence.experience.dto.ExtractedExperienceRecordDto;
import com.hyrrapp.modules.resumeintelligence.experience.service.ResumeExperienceExtractionService;
import com.hyrrapp.modules.resumeintelligence.timeline.dto.*;
import com.hyrrapp.modules.resumeintelligence.timeline.engine.EmploymentTimelineEngine;
import com.hyrrapp.modules.resumeintelligence.timeline.engine.EmploymentTimelineEngineImpl;
import com.hyrrapp.modules.resumeintelligence.timeline.entity.ResumeEmploymentTimelineEntity;
import com.hyrrapp.modules.resumeintelligence.timeline.enums.TimelineOverallStatus;
import com.hyrrapp.modules.resumeintelligence.timeline.model.*;
import com.hyrrapp.modules.resumeintelligence.timeline.repository.ResumeEmploymentTimelineRepository;
import com.hyrrapp.modules.resumeintelligence.timeline.service.ResumeEmploymentTimelineService;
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

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class ResumeEmploymentTimelineServiceImpl implements ResumeEmploymentTimelineService {

    private final UserDocumentRepository userDocumentRepository;
    private final UserRepository userRepository;
    private final ResumeVersionRepository versionRepository;
    private final ResumeVersionService resumeVersionService;
    private final ResumeExperienceExtractionService experienceExtractionService;
    private final EmploymentTimelineEngine timelineEngine;
    private final ResumeEmploymentTimelineRepository timelineRepository;
    private final ResumeParsingResultRepository parsingResultRepository;

    private final ObjectMapper objectMapper = new ObjectMapper()
            .registerModule(new JavaTimeModule())
            .disable(SerializationFeature.WRITE_DATES_AS_TIMESTAMPS)
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

    @Override
    @Transactional
    public ResumeEmploymentTimelineProfileDto calculateTimeline(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        // Security scan verification
        validateScanStatus(doc);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        // 1. Fetch extracted experience records from Module 08
        List<ExtractedExperienceRecordDto> experienceRecords = Collections.emptyList();
        try {
            ExtractedExperienceProfileDto expDto = experienceExtractionService.getExperienceForDocument(principal, documentId);
            if (expDto != null && expDto.getRecords() != null) {
                experienceRecords = expDto.getRecords();
            }
        } catch (Exception ex) {
            log.info("Experience not yet extracted for document {}, triggering extraction now: {}", documentId, ex.getMessage());
            try {
                ExtractedExperienceProfileDto expDto = experienceExtractionService.extractExperience(principal, documentId);
                if (expDto != null && expDto.getRecords() != null) {
                    experienceRecords = expDto.getRecords();
                }
            } catch (Exception e) {
                log.warn("Failed to extract experience for document {}: {}", documentId, e.getMessage());
            }
        }

        // 2. Run deterministic timeline engine
        ResumeEmploymentTimelineProfile profile = timelineEngine.calculateTimeline(
                version.getId(),
                doc.getId(),
                user.getId(),
                experienceRecords,
                LocalDate.now()
        );

        // 3. Persist entity
        ResumeEmploymentTimelineEntity entity = timelineRepository.findByResumeVersionId(version.getId())
                .orElseGet(() -> ResumeEmploymentTimelineEntity.builder()
                        .resumeVersion(version)
                        .document(doc)
                        .candidate(user)
                        .build());

        entity.setStatus(profile.getStatus());
        entity.setGrossDurationMonths(profile.getGrossDurationMonths());
        entity.setDistinctDurationMonths(profile.getDistinctDurationMonths());
        entity.setRolesCount(profile.getRolesCount());
        entity.setOverlapsCount(profile.getOverlapsCount());
        entity.setGapsCount(profile.getGapsCount());
        entity.setExcludedRolesCount(profile.getExcludedRolesCount());
        entity.setRolesTimelineJson(serializeJson(mapRolesToDto(profile.getRoles())));
        entity.setOverlapsJson(serializeJson(mapOverlapsToDto(profile.getOverlaps())));
        entity.setGapsJson(serializeJson(mapGapsToDto(profile.getGaps())));
        entity.setWarnings(String.join(" | ", profile.getWarnings()));
        entity.setDurationMs(profile.getDurationMs());
        entity.setCalculatedAt(LocalDateTime.now());

        ResumeEmploymentTimelineEntity saved = timelineRepository.save(entity);

        // 4. Synchronize with ResumeParsingResult
        syncWithParsingResult(version, user, saved);

        return mapEntityToDto(saved);
    }

    @Override
    @Transactional
    public ResumeEmploymentTimelineProfileDto getTimelineForDocument(UserPrincipal principal, Long documentId) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        ResumeVersion version = resumeVersionService.getOrCreateVersionForDocument(user, doc);

        Optional<ResumeEmploymentTimelineEntity> existing = timelineRepository.findByResumeVersionId(version.getId());
        if (existing.isPresent()) {
            return mapEntityToDto(existing.get());
        }

        log.info("Employment timeline not found for document {}, calculating on demand", documentId);
        return calculateTimeline(principal, documentId);
    }

    @Override
    @Transactional(readOnly = true)
    public ResumeEmploymentTimelineProfileDto getTimelineForVersion(UserPrincipal principal, Long documentId, Integer versionNumber) {
        User user = resolveUser(principal);
        UserDocument doc = findAuthorizedDocument(user, documentId);

        Long rootDocId = doc.getParentDocumentId() != null ? doc.getParentDocumentId() : doc.getId();

        ResumeVersion version = versionRepository.findByRootDocumentIdAndVersionNumber(rootDocId, versionNumber)
                .orElseThrow(() -> new ResourceNotFoundException("Resume version " + versionNumber + " not found for root document: " + rootDocId));

        if (!version.getCandidateId().equals(user.getId())) {
            throw new AccessDeniedException("You do not own this resume version");
        }

        ResumeEmploymentTimelineEntity entity = timelineRepository.findByResumeVersionId(version.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Employment timeline has not yet been calculated for version: " + versionNumber));

        return mapEntityToDto(entity);
    }

    private void syncWithParsingResult(ResumeVersion version, User user, ResumeEmploymentTimelineEntity entity) {
        try {
            ResumeParsingResultEntity parsing = parsingResultRepository.findByResumeVersionId(version.getId())
                    .orElseGet(() -> ResumeParsingResultEntity.builder()
                            .resumeVersion(version)
                            .candidate(user)
                            .parserVersion("1.0.0")
                            .schemaVersion("v1")
                            .build());

            if (parsing.getStatus() == null || parsing.getStatus() == ParsingStatus.PENDING) {
                parsing.setStatus(entity.getRolesCount() > 0 ? ParsingStatus.PARSED : ParsingStatus.PARTIAL);
            }
            parsing.setParsedAt(LocalDateTime.now());
            parsingResultRepository.save(parsing);
        } catch (Exception ex) {
            log.warn("Failed to synchronize parsing result with employment timeline for version {}: {}",
                    version.getId(), ex.getMessage());
        }
    }

    private void validateScanStatus(UserDocument doc) {
        if (doc.getScanStatus() != null) {
            String scan = doc.getScanStatus().toUpperCase(Locale.ROOT);
            if (scan.contains("INFECTED") || scan.contains("QUARANTINED") || scan.contains("SCAN_FAILED")) {
                log.warn("Blocked timeline calculation on document ID {} due to security scan status [{}]", doc.getId(), scan);
                throw new BadRequestException("Document " + doc.getId() + " cannot be processed due to security scan status: " + doc.getScanStatus());
            }
        }
    }

    private User resolveUser(UserPrincipal principal) {
        if (principal == null || principal.getId() == null) {
            throw new AccessDeniedException("Authentication required to access resume employment timeline");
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

        return doc;
    }

    private String serializeJson(Object object) {
        if (object == null) return "[]";
        try {
            return objectMapper.writeValueAsString(object);
        } catch (Exception ex) {
            log.warn("Error serializing timeline JSON payload: {}", ex.getMessage());
            return "[]";
        }
    }

    private ResumeEmploymentTimelineProfileDto mapEntityToDto(ResumeEmploymentTimelineEntity entity) {
        List<TimelineRoleRecordDto> roles = Collections.emptyList();
        if (entity.getRolesTimelineJson() != null && !entity.getRolesTimelineJson().isBlank()) {
            try {
                roles = objectMapper.readValue(entity.getRolesTimelineJson(), new TypeReference<List<TimelineRoleRecordDto>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize roles timeline JSON: {}", ex.getMessage());
            }
        }

        List<TimelineOverlapRecordDto> overlaps = Collections.emptyList();
        if (entity.getOverlapsJson() != null && !entity.getOverlapsJson().isBlank()) {
            try {
                overlaps = objectMapper.readValue(entity.getOverlapsJson(), new TypeReference<List<TimelineOverlapRecordDto>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize overlaps JSON: {}", ex.getMessage());
            }
        }

        List<TimelineGapRecordDto> gaps = Collections.emptyList();
        if (entity.getGapsJson() != null && !entity.getGapsJson().isBlank()) {
            try {
                gaps = objectMapper.readValue(entity.getGapsJson(), new TypeReference<List<TimelineGapRecordDto>>() {});
            } catch (Exception ex) {
                log.warn("Failed to deserialize gaps JSON: {}", ex.getMessage());
            }
        }

        List<String> warnings = Collections.emptyList();
        if (entity.getWarnings() != null && !entity.getWarnings().isBlank()) {
            warnings = Arrays.asList(entity.getWarnings().split("\\s*\\|\\s*"));
        }

        return ResumeEmploymentTimelineProfileDto.builder()
                .resumeVersionId(entity.getResumeVersion().getId())
                .documentId(entity.getDocument().getId())
                .candidateId(entity.getCandidate().getId())
                .status(entity.getStatus())
                .grossDurationMonths(entity.getGrossDurationMonths())
                .grossDurationDisplay(EmploymentTimelineEngineImpl.formatDuration(entity.getGrossDurationMonths()))
                .distinctDurationMonths(entity.getDistinctDurationMonths())
                .distinctDurationDisplay(EmploymentTimelineEngineImpl.formatDuration(entity.getDistinctDurationMonths()))
                .rolesCount(entity.getRolesCount())
                .overlapsCount(entity.getOverlapsCount())
                .gapsCount(entity.getGapsCount())
                .excludedRolesCount(entity.getExcludedRolesCount())
                .roles(roles)
                .overlaps(overlaps)
                .gaps(gaps)
                .warnings(warnings)
                .calculatedAt(entity.getCalculatedAt())
                .durationMs(entity.getDurationMs())
                .build();
    }

    private List<TimelineRoleRecordDto> mapRolesToDto(List<TimelineRoleRecord> models) {
        if (models == null) return Collections.emptyList();
        return models.stream().map(m -> TimelineRoleRecordDto.builder()
                .recordId(m.getRecordId())
                .orderIndex(m.getOrderIndex())
                .companyName(m.getCompanyName())
                .jobTitle(m.getJobTitle())
                .rawDateRange(m.getRawDateRange())
                .startDate(mapDateToDto(m.getStartDate()))
                .endDate(mapDateToDto(m.getEndDate()))
                .durationMonths(m.getDurationMonths())
                .durationDisplay(m.getDurationDisplay())
                .isCurrent(m.isCurrent())
                .status(m.getStatus())
                .warnings(m.getWarnings())
                .build()).collect(Collectors.toList());
    }

    private ParsedTimelineDateDto mapDateToDto(ParsedTimelineDate date) {
        if (date == null) return null;
        return ParsedTimelineDateDto.builder()
                .rawText(date.getRawText())
                .date(date.getDate())
                .precision(date.getPrecision())
                .isCurrent(date.isCurrent())
                .isAmbiguous(date.isAmbiguous())
                .validationMessage(date.getValidationMessage())
                .build();
    }

    private List<TimelineOverlapRecordDto> mapOverlapsToDto(List<TimelineOverlapRecord> models) {
        if (models == null) return Collections.emptyList();
        return models.stream().map(m -> TimelineOverlapRecordDto.builder()
                .roleAId(m.getRoleAId())
                .roleBId(m.getRoleBId())
                .companyA(m.getCompanyA())
                .companyB(m.getCompanyB())
                .titleA(m.getTitleA())
                .titleB(m.getTitleB())
                .overlapStart(m.getOverlapStart())
                .overlapEnd(m.getOverlapEnd())
                .overlapMonths(m.getOverlapMonths())
                .durationDisplay(m.getDurationDisplay())
                .explanation(m.getExplanation())
                .build()).collect(Collectors.toList());
    }

    private List<TimelineGapRecordDto> mapGapsToDto(List<TimelineGapRecord> models) {
        if (models == null) return Collections.emptyList();
        return models.stream().map(m -> TimelineGapRecordDto.builder()
                .prevRoleRecordId(m.getPrevRoleRecordId())
                .nextRoleRecordId(m.getNextRoleRecordId())
                .prevCompany(m.getPrevCompany())
                .nextCompany(m.getNextCompany())
                .gapStart(m.getGapStart())
                .gapEnd(m.getGapEnd())
                .gapMonths(m.getGapMonths())
                .durationDisplay(m.getDurationDisplay())
                .explanation(m.getExplanation())
                .build()).collect(Collectors.toList());
    }
}
