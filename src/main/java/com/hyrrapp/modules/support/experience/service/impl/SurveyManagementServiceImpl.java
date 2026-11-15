package com.hyrrapp.modules.support.experience.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.*;
import com.hyrrapp.modules.support.experience.entity.*;
import com.hyrrapp.modules.support.experience.repository.*;
import com.hyrrapp.modules.support.experience.service.SurveyManagementService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class SurveyManagementServiceImpl implements SurveyManagementService {

    private final SurveyRepository surveyRepository;
    private final SurveyVersionRepository versionRepository;
    private final SurveyQuestionRepository questionRepository;
    private final CustomerExperienceAuditEventRepository auditEventRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<SurveyDto> listSurveys() {
        return surveyRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SurveyDto getSurvey(String surveyId) {
        SurveyEntity entity = surveyRepository.findBySurveyId(surveyId)
                .or(() -> surveyRepository.findByCode(surveyId))
                .orElseThrow(() -> new IllegalArgumentException("Survey not found: " + surveyId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public SurveyDto createSurvey(CreateSurveyRequest request, UserPrincipal principal) {
        String code = request.getCode();
        if (code == null || code.isBlank()) {
            code = "CXS-" + request.getName().toUpperCase().replaceAll("[^A-Z0-9]", "-").replaceAll("-+", "-");
            if (code.length() > 30) code = code.substring(0, 30);
        }

        String surveyId = "CXS-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        SurveyEntity survey = SurveyEntity.builder()
                .surveyId(surveyId)
                .code(code)
                .name(request.getName())
                .description(request.getDescription())
                .purpose(request.getPurpose() != null ? request.getPurpose().toUpperCase() : "POST_RESOLUTION")
                .categoryScope(request.getCategoryScope() != null ? request.getCategoryScope().toUpperCase() : "ALL")
                .triggeringEvent(request.getTriggeringEvent() != null ? request.getTriggeringEvent().toUpperCase() : "TICKET_RESOLVED")
                .channel(request.getChannel() != null ? request.getChannel().toUpperCase() : "PORTAL")
                .status("DRAFT")
                .currentVersion(1)
                .defaultCsatScale(request.getDefaultCsatScale() != null ? request.getDefaultCsatScale().toUpperCase() : "FIVE_POINT")
                .defaultCesScale(request.getDefaultCesScale() != null ? request.getDefaultCesScale().toUpperCase() : "SEVEN_POINT")
                .cesDirection(request.getCesDirection() != null ? request.getCesDirection().toUpperCase() : "HIGHER_IS_EASIER")
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        SurveyEntity saved = surveyRepository.save(survey);

        if (request.getQuestions() != null && !request.getQuestions().isEmpty()) {
            List<SurveyQuestionEntity> questions = createQuestionEntities(saved, request.getQuestions());
            questionRepository.saveAll(questions);
            saved.setQuestions(questions);
        }

        recordAudit("SURVEY", surveyId, "SURVEY_CREATED", actorId, principal != null ? principal.getUsername() : "Admin", "Created survey draft " + survey.getName());
        log.info("Created CX survey draft {} with id {}", survey.getCode(), surveyId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public SurveyDto updateSurvey(String surveyId, UpdateSurveyRequest request, UserPrincipal principal) {
        SurveyEntity entity = surveyRepository.findBySurveyId(surveyId)
                .or(() -> surveyRepository.findByCode(surveyId))
                .orElseThrow(() -> new IllegalArgumentException("Survey not found: " + surveyId));

        if ("PUBLISHED".equals(entity.getStatus())) {
            throw new IllegalStateException("Cannot directly mutate a published survey. Changes must be drafted or a new version published.");
        }

        if (request.getName() != null) entity.setName(request.getName());
        if (request.getDescription() != null) entity.setDescription(request.getDescription());
        if (request.getPurpose() != null) entity.setPurpose(request.getPurpose().toUpperCase());
        if (request.getCategoryScope() != null) entity.setCategoryScope(request.getCategoryScope().toUpperCase());
        if (request.getTriggeringEvent() != null) entity.setTriggeringEvent(request.getTriggeringEvent().toUpperCase());
        if (request.getChannel() != null) entity.setChannel(request.getChannel().toUpperCase());
        if (request.getDefaultCsatScale() != null) entity.setDefaultCsatScale(request.getDefaultCsatScale().toUpperCase());
        if (request.getDefaultCesScale() != null) entity.setDefaultCesScale(request.getDefaultCesScale().toUpperCase());
        if (request.getCesDirection() != null) entity.setCesDirection(request.getCesDirection().toUpperCase());

        if (request.getQuestions() != null) {
            questionRepository.deleteBySurvey_SurveyId(entity.getSurveyId());
            List<SurveyQuestionEntity> questions = createQuestionEntities(entity, request.getQuestions());
            questionRepository.saveAll(questions);
            entity.setQuestions(questions);
        }

        entity.setUpdatedAt(LocalDateTime.now());
        SurveyEntity saved = surveyRepository.save(entity);

        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("SURVEY", surveyId, "SURVEY_UPDATED", actorId, principal != null ? principal.getUsername() : "Admin", "Updated survey draft definition");
        return toDto(saved);
    }

    @Override
    @Transactional
    public SurveyDto publishSurvey(String surveyId, UserPrincipal principal) {
        SurveyEntity entity = surveyRepository.findBySurveyId(surveyId)
                .or(() -> surveyRepository.findByCode(surveyId))
                .orElseThrow(() -> new IllegalArgumentException("Survey not found: " + surveyId));

        List<SurveyQuestionEntity> questions = questionRepository.findBySurvey_SurveyIdOrderByDisplayOrderAsc(entity.getSurveyId());
        if (questions.isEmpty()) {
            throw new IllegalStateException("Cannot publish survey without at least one valid question");
        }

        int newVersion = entity.getCurrentVersion();
        if ("PUBLISHED".equals(entity.getStatus())) {
            newVersion += 1;
        }

        String versionId = "CXV-" + entity.getSurveyId() + "-V" + newVersion;
        Long actorId = principal != null ? principal.getId() : 1L;

        String snapshotJson;
        try {
            Map<String, Object> snapshot = new HashMap<>();
            snapshot.put("surveyId", entity.getSurveyId());
            snapshot.put("code", entity.getCode());
            snapshot.put("name", entity.getName());
            snapshot.put("version", newVersion);
            snapshot.put("purpose", entity.getPurpose());
            snapshot.put("defaultCsatScale", entity.getDefaultCsatScale());
            snapshot.put("defaultCesScale", entity.getDefaultCesScale());
            snapshot.put("cesDirection", entity.getCesDirection());
            snapshot.put("questionsCount", questions.size());
            snapshot.put("questions", questions.stream().map(q -> Map.of(
                    "questionId", q.getQuestionId(),
                    "text", q.getQuestionText(),
                    "type", q.getQuestionType(),
                    "dimension", q.getDimension(),
                    "scaleMin", q.getScaleMin(),
                    "scaleMax", q.getScaleMax(),
                    "scaleDirection", q.getScaleDirection()
            )).collect(Collectors.toList()));

            snapshotJson = objectMapper.writeValueAsString(snapshot);
        } catch (Exception e) {
            snapshotJson = "{\"surveyId\":\"" + entity.getSurveyId() + "\",\"version\":" + newVersion + "}";
        }

        SurveyVersionEntity versionEntity = SurveyVersionEntity.builder()
                .versionId(versionId)
                .survey(entity)
                .versionNumber(newVersion)
                .status("PUBLISHED")
                .surveySnapshotJson(snapshotJson)
                .publishedById(actorId)
                .publishedAt(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .build();

        versionRepository.save(versionEntity);

        entity.setStatus("PUBLISHED");
        entity.setCurrentVersion(newVersion);
        entity.setUpdatedAt(LocalDateTime.now());
        SurveyEntity saved = surveyRepository.save(entity);

        recordAudit("SURVEY", entity.getSurveyId(), "SURVEY_PUBLISHED", actorId, principal != null ? principal.getUsername() : "Admin", "Published survey version " + newVersion);
        log.info("Published CX survey {} version {}", entity.getCode(), newVersion);
        return toDto(saved);
    }

    @Override
    @Transactional
    public SurveyDto retireSurvey(String surveyId, UserPrincipal principal) {
        SurveyEntity entity = surveyRepository.findBySurveyId(surveyId)
                .or(() -> surveyRepository.findByCode(surveyId))
                .orElseThrow(() -> new IllegalArgumentException("Survey not found: " + surveyId));

        entity.setStatus("RETIRED");
        entity.setUpdatedAt(LocalDateTime.now());
        SurveyEntity saved = surveyRepository.save(entity);

        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("SURVEY", entity.getSurveyId(), "SURVEY_RETIRED", actorId, principal != null ? principal.getUsername() : "Admin", "Retired survey");
        log.info("Retired CX survey {}", entity.getCode());
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SurveyVersionDto> getSurveyVersions(String surveyId) {
        return versionRepository.findBySurvey_SurveyIdOrderByVersionNumberDesc(surveyId).stream()
                .map(this::toVersionDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public SurveyVersionDto getSurveyVersion(String surveyId, Integer versionNumber) {
        SurveyVersionEntity entity = versionRepository.findBySurvey_SurveyIdAndVersionNumber(surveyId, versionNumber)
                .orElseThrow(() -> new IllegalArgumentException("Survey version not found for " + surveyId + " v" + versionNumber));
        return toVersionDto(entity);
    }

    private List<SurveyQuestionEntity> createQuestionEntities(SurveyEntity survey, List<CreateQuestionRequest> requests) {
        List<SurveyQuestionEntity> list = new ArrayList<>();
        int order = 1;
        for (CreateQuestionRequest r : requests) {
            String qId = "CXQ-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
            SurveyQuestionEntity q = SurveyQuestionEntity.builder()
                    .questionId(qId)
                    .survey(survey)
                    .questionText(r.getQuestionText())
                    .questionType(r.getQuestionType() != null ? r.getQuestionType().toUpperCase() : "CSAT_RATING")
                    .dimension(r.getDimension() != null ? r.getDimension().toUpperCase() : "OVERALL_SATISFACTION")
                    .responseScale(r.getResponseScale() != null ? r.getResponseScale().toUpperCase() : "FIVE_POINT")
                    .scaleMin(r.getScaleMin() != null ? r.getScaleMin() : 1)
                    .scaleMax(r.getScaleMax() != null ? r.getScaleMax() : 5)
                    .scaleLowLabel(r.getScaleLowLabel() != null ? r.getScaleLowLabel() : "Low")
                    .scaleHighLabel(r.getScaleHighLabel() != null ? r.getScaleHighLabel() : "High")
                    .scaleDirection(r.getScaleDirection() != null ? r.getScaleDirection().toUpperCase() : survey.getCesDirection())
                    .requiredFlag(r.getRequiredFlag() != null ? r.getRequiredFlag() : true)
                    .displayOrder(r.getDisplayOrder() != null ? r.getDisplayOrder() : order++)
                    .optionsJson(r.getOptionsJson())
                    .createdAt(LocalDateTime.now())
                    .build();
            list.add(q);
        }
        return list;
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        CustomerExperienceAuditEventEntity event = CustomerExperienceAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("ADMIN")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private SurveyDto toDto(SurveyEntity entity) {
        List<SurveyQuestionDto> qDtos = entity.getQuestions() != null
                ? entity.getQuestions().stream().map(this::toQuestionDto).collect(Collectors.toList())
                : questionRepository.findBySurvey_SurveyIdOrderByDisplayOrderAsc(entity.getSurveyId()).stream().map(this::toQuestionDto).collect(Collectors.toList());

        List<SurveyVersionDto> vDtos = entity.getVersions() != null
                ? entity.getVersions().stream().map(this::toVersionDto).collect(Collectors.toList())
                : versionRepository.findBySurvey_SurveyIdOrderByVersionNumberDesc(entity.getSurveyId()).stream().map(this::toVersionDto).collect(Collectors.toList());

        return SurveyDto.builder()
                .surveyId(entity.getSurveyId())
                .code(entity.getCode())
                .name(entity.getName())
                .description(entity.getDescription())
                .purpose(entity.getPurpose())
                .categoryScope(entity.getCategoryScope())
                .triggeringEvent(entity.getTriggeringEvent())
                .channel(entity.getChannel())
                .status(entity.getStatus())
                .currentVersion(entity.getCurrentVersion())
                .defaultCsatScale(entity.getDefaultCsatScale())
                .defaultCesScale(entity.getDefaultCesScale())
                .cesDirection(entity.getCesDirection())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .questions(qDtos)
                .versions(vDtos)
                .build();
    }

    private SurveyQuestionDto toQuestionDto(SurveyQuestionEntity entity) {
        return SurveyQuestionDto.builder()
                .questionId(entity.getQuestionId())
                .surveyId(entity.getSurvey() != null ? entity.getSurvey().getSurveyId() : null)
                .questionText(entity.getQuestionText())
                .questionType(entity.getQuestionType())
                .dimension(entity.getDimension())
                .responseScale(entity.getResponseScale())
                .scaleMin(entity.getScaleMin())
                .scaleMax(entity.getScaleMax())
                .scaleLowLabel(entity.getScaleLowLabel())
                .scaleHighLabel(entity.getScaleHighLabel())
                .scaleDirection(entity.getScaleDirection())
                .requiredFlag(entity.getRequiredFlag())
                .displayOrder(entity.getDisplayOrder())
                .optionsJson(entity.getOptionsJson())
                .build();
    }

    private SurveyVersionDto toVersionDto(SurveyVersionEntity entity) {
        return SurveyVersionDto.builder()
                .versionId(entity.getVersionId())
                .surveyId(entity.getSurvey() != null ? entity.getSurvey().getSurveyId() : null)
                .versionNumber(entity.getVersionNumber())
                .status(entity.getStatus())
                .surveySnapshotJson(entity.getSurveySnapshotJson())
                .publishedById(entity.getPublishedById())
                .publishedAt(entity.getPublishedAt())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
