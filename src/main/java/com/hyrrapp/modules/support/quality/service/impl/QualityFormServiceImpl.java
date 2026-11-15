package com.hyrrapp.modules.support.quality.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.*;
import com.hyrrapp.modules.support.quality.entity.*;
import com.hyrrapp.modules.support.quality.repository.*;
import com.hyrrapp.modules.support.quality.service.QualityFormService;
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
public class QualityFormServiceImpl implements QualityFormService {

    private final QualityFormRepository formRepository;
    private final QualityFormVersionRepository versionRepository;
    private final QualityCriterionRepository criterionRepository;
    private final QualityAuditEventRepository auditEventRepository;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<QualityFormDto> listForms() {
        return formRepository.findAll().stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public QualityFormDto getForm(String formId) {
        QualityFormEntity entity = formRepository.findByFormId(formId)
                .orElseThrow(() -> new IllegalArgumentException("Quality form not found: " + formId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public QualityFormDto createForm(CreateQualityFormRequest request, UserPrincipal principal) {
        String formId = "SQF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        QualityFormEntity form = QualityFormEntity.builder()
                .formId(formId)
                .name(request.getName())
                .description(request.getDescription())
                .applicableCategory(request.getApplicableCategory() != null ? request.getApplicableCategory().toUpperCase() : "ALL")
                .reviewType(request.getReviewType() != null ? request.getReviewType().toUpperCase() : "POST_RESOLUTION")
                .status("DRAFT")
                .currentVersion(1)
                .scoringModel(request.getScoringModel() != null ? request.getScoringModel().toUpperCase() : "WEIGHTED_PERCENTAGE")
                .passThreshold(request.getPassThreshold() != null ? request.getPassThreshold() : 85.0)
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        QualityFormEntity saved = formRepository.save(form);

        if (request.getCriteria() != null && !request.getCriteria().isEmpty()) {
            List<QualityCriterionEntity> criteria = new ArrayList<>();
            int order = 1;
            for (var cReq : request.getCriteria()) {
                String cId = "CRIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                QualityCriterionEntity criterion = QualityCriterionEntity.builder()
                        .criterionId(cId)
                        .form(saved)
                        .title(cReq.getTitle())
                        .description(cReq.getDescription())
                        .category(cReq.getCategory() != null ? cReq.getCategory().toUpperCase() : "COMMUNICATION_QUALITY")
                        .requiredFlag(cReq.getRequiredFlag() != null ? cReq.getRequiredFlag() : true)
                        .maxPoints(cReq.getMaxPoints() != null ? cReq.getMaxPoints() : 10.0)
                        .responseType(cReq.getResponseType() != null ? cReq.getResponseType().toUpperCase() : "RATING")
                        .criticalFailure(Boolean.TRUE.equals(cReq.getCriticalFailure()))
                        .displayOrder(cReq.getDisplayOrder() != null ? cReq.getDisplayOrder() : order++)
                        .optionsJson(cReq.getOptionsJson())
                        .createdAt(LocalDateTime.now())
                        .build();
                criteria.add(criterion);
            }
            criterionRepository.saveAll(criteria);
            saved.setCriteria(criteria);
        }

        recordAudit("FORM", formId, "FORM_CREATED", actorId, principal != null ? principal.getUsername() : "Admin", "Created draft quality form");
        log.info("Created quality form {} by user {}", formId, actorId);
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityFormDto updateForm(String formId, UpdateQualityFormRequest request, UserPrincipal principal) {
        QualityFormEntity entity = formRepository.findByFormId(formId)
                .orElseThrow(() -> new IllegalArgumentException("Quality form not found: " + formId));

        if ("PUBLISHED".equals(entity.getStatus()) && request.getStatus() == null) {
            throw new IllegalStateException("Published forms cannot be modified directly. Create a new version or edit a draft.");
        }

        if (request.getName() != null && !request.getName().isBlank()) {
            entity.setName(request.getName());
        }
        if (request.getDescription() != null) {
            entity.setDescription(request.getDescription());
        }
        if (request.getApplicableCategory() != null) {
            entity.setApplicableCategory(request.getApplicableCategory().toUpperCase());
        }
        if (request.getReviewType() != null) {
            entity.setReviewType(request.getReviewType().toUpperCase());
        }
        if (request.getPassThreshold() != null) {
            entity.setPassThreshold(request.getPassThreshold());
        }
        if (request.getStatus() != null && !request.getStatus().isBlank()) {
            entity.setStatus(request.getStatus().toUpperCase());
        }

        if (request.getCriteria() != null && !request.getCriteria().isEmpty()) {
            criterionRepository.deleteByForm_FormId(formId);
            List<QualityCriterionEntity> criteria = new ArrayList<>();
            int order = 1;
            for (var cReq : request.getCriteria()) {
                String cId = "CRIT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
                QualityCriterionEntity criterion = QualityCriterionEntity.builder()
                        .criterionId(cId)
                        .form(entity)
                        .title(cReq.getTitle())
                        .description(cReq.getDescription())
                        .category(cReq.getCategory() != null ? cReq.getCategory().toUpperCase() : "COMMUNICATION_QUALITY")
                        .requiredFlag(cReq.getRequiredFlag() != null ? cReq.getRequiredFlag() : true)
                        .maxPoints(cReq.getMaxPoints() != null ? cReq.getMaxPoints() : 10.0)
                        .responseType(cReq.getResponseType() != null ? cReq.getResponseType().toUpperCase() : "RATING")
                        .criticalFailure(Boolean.TRUE.equals(cReq.getCriticalFailure()))
                        .displayOrder(cReq.getDisplayOrder() != null ? cReq.getDisplayOrder() : order++)
                        .optionsJson(cReq.getOptionsJson())
                        .createdAt(LocalDateTime.now())
                        .build();
                criteria.add(criterion);
            }
            criterionRepository.saveAll(criteria);
            entity.setCriteria(criteria);
        }

        entity.setUpdatedAt(LocalDateTime.now());
        QualityFormEntity saved = formRepository.save(entity);
        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("FORM", formId, "FORM_UPDATED", actorId, principal != null ? principal.getUsername() : "Admin", "Updated quality form definition");
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityFormDto publishForm(String formId, UserPrincipal principal) {
        QualityFormEntity entity = formRepository.findByFormId(formId)
                .orElseThrow(() -> new IllegalArgumentException("Quality form not found: " + formId));

        List<QualityCriterionEntity> criteria = criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc(formId);
        if (criteria.isEmpty()) {
            throw new IllegalStateException("Cannot publish a quality form without at least one criterion");
        }

        int newVersion = entity.getCurrentVersion();
        if ("PUBLISHED".equals(entity.getStatus())) {
            newVersion += 1;
        }

        String versionId = "SQV-" + formId + "-V" + newVersion;
        Long actorId = principal != null ? principal.getId() : 1L;

        String snapshotJson;
        try {
            Map<String, Object> snapshot = new HashMap<>();
            snapshot.put("formId", entity.getFormId());
            snapshot.put("name", entity.getName());
            snapshot.put("version", newVersion);
            snapshot.put("applicableCategory", entity.getApplicableCategory());
            snapshot.put("reviewType", entity.getReviewType());
            snapshot.put("passThreshold", entity.getPassThreshold());
            snapshot.put("criteriaCount", criteria.size());
            snapshot.put("criteria", criteria.stream().map(c -> Map.of(
                    "criterionId", c.getCriterionId(),
                    "title", c.getTitle(),
                    "category", c.getCategory(),
                    "maxPoints", c.getMaxPoints(),
                    "required", c.getRequiredFlag(),
                    "criticalFailure", c.getCriticalFailure()
            )).collect(Collectors.toList()));
            snapshotJson = objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException e) {
            snapshotJson = "{\"formId\":\"" + formId + "\",\"version\":" + newVersion + "}";
        }

        QualityFormVersionEntity versionEntity = QualityFormVersionEntity.builder()
                .versionId(versionId)
                .formId(formId)
                .versionNumber(newVersion)
                .status("PUBLISHED")
                .formSnapshotJson(snapshotJson)
                .publishedById(actorId)
                .publishedAt(LocalDateTime.now())
                .build();

        versionRepository.save(versionEntity);

        entity.setStatus("PUBLISHED");
        entity.setCurrentVersion(newVersion);
        entity.setUpdatedAt(LocalDateTime.now());
        QualityFormEntity saved = formRepository.save(entity);

        recordAudit("FORM", formId, "FORM_PUBLISHED", actorId, principal != null ? principal.getUsername() : "Admin", "Published form version " + newVersion);
        log.info("Published quality form {} version {}", formId, newVersion);
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityFormDto retireForm(String formId, UserPrincipal principal) {
        QualityFormEntity entity = formRepository.findByFormId(formId)
                .orElseThrow(() -> new IllegalArgumentException("Quality form not found: " + formId));

        entity.setStatus("RETIRED");
        entity.setUpdatedAt(LocalDateTime.now());
        QualityFormEntity saved = formRepository.save(entity);

        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("FORM", formId, "FORM_RETIRED", actorId, principal != null ? principal.getUsername() : "Admin", "Retired quality form");
        log.info("Retired quality form {} by user {}", formId, actorId);
        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<QualityFormVersionDto> getFormVersions(String formId) {
        return versionRepository.findByFormIdOrderByVersionNumberDesc(formId).stream()
                .map(this::toVersionDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public QualityFormVersionDto getFormVersion(String formId, Integer versionNumber) {
        QualityFormVersionEntity entity = versionRepository.findByFormIdAndVersionNumber(formId, versionNumber)
                .orElseThrow(() -> new IllegalArgumentException("Form version not found for form " + formId + " v" + versionNumber));
        return toVersionDto(entity);
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        QualityAuditEventEntity event = QualityAuditEventEntity.builder()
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

    private QualityFormDto toDto(QualityFormEntity entity) {
        List<QualityCriterionEntity> criteria = entity.getCriteria() != null && !entity.getCriteria().isEmpty()
                ? entity.getCriteria()
                : criterionRepository.findByForm_FormIdOrderByDisplayOrderAsc(entity.getFormId());

        return QualityFormDto.builder()
                .formId(entity.getFormId())
                .name(entity.getName())
                .description(entity.getDescription())
                .applicableCategory(entity.getApplicableCategory())
                .reviewType(entity.getReviewType())
                .status(entity.getStatus())
                .currentVersion(entity.getCurrentVersion())
                .scoringModel(entity.getScoringModel())
                .passThreshold(entity.getPassThreshold())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .criteria(criteria.stream().map(this::toCriterionDto).collect(Collectors.toList()))
                .build();
    }

    private QualityCriterionDto toCriterionDto(QualityCriterionEntity entity) {
        return QualityCriterionDto.builder()
                .criterionId(entity.getCriterionId())
                .formId(entity.getForm() != null ? entity.getForm().getFormId() : null)
                .title(entity.getTitle())
                .description(entity.getDescription())
                .category(entity.getCategory())
                .requiredFlag(entity.getRequiredFlag())
                .maxPoints(entity.getMaxPoints())
                .responseType(entity.getResponseType())
                .criticalFailure(entity.getCriticalFailure())
                .displayOrder(entity.getDisplayOrder())
                .optionsJson(entity.getOptionsJson())
                .createdAt(entity.getCreatedAt())
                .build();
    }

    private QualityFormVersionDto toVersionDto(QualityFormVersionEntity entity) {
        return QualityFormVersionDto.builder()
                .versionId(entity.getVersionId())
                .formId(entity.getFormId())
                .versionNumber(entity.getVersionNumber())
                .status(entity.getStatus())
                .formSnapshotJson(entity.getFormSnapshotJson())
                .publishedById(entity.getPublishedById())
                .publishedAt(entity.getPublishedAt())
                .retiredAt(entity.getRetiredAt())
                .build();
    }
}

