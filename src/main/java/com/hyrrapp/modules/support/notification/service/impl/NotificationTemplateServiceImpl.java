package com.hyrrapp.modules.support.notification.service.impl;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.modules.support.notification.dto.*;
import com.hyrrapp.modules.support.notification.entity.NotificationAuditEventEntity;
import com.hyrrapp.modules.support.notification.entity.NotificationTemplateEntity;
import com.hyrrapp.modules.support.notification.entity.NotificationTemplateVersionEntity;
import com.hyrrapp.modules.support.notification.repository.NotificationAuditEventRepository;
import com.hyrrapp.modules.support.notification.repository.NotificationTemplateRepository;
import com.hyrrapp.modules.support.notification.repository.NotificationTemplateVersionRepository;
import com.hyrrapp.modules.support.notification.service.NotificationTemplateService;
import com.hyrrapp.modules.support.notification.service.TemplateRenderingEngine;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationTemplateServiceImpl implements NotificationTemplateService {

    private final NotificationTemplateRepository templateRepository;
    private final NotificationTemplateVersionRepository versionRepository;
    private final NotificationAuditEventRepository auditEventRepository;
    private final TemplateRenderingEngine renderingEngine;
    private final ObjectMapper objectMapper;

    @Override
    @Transactional(readOnly = true)
    public List<NotificationTemplateDto> getAllTemplates(String category, String status) {
        List<NotificationTemplateEntity> entities;
        if (category != null && !category.isBlank()) {
            entities = templateRepository.findByCategory(category);
        } else if (status != null && !status.isBlank()) {
            entities = templateRepository.findByStatus(status);
        } else {
            entities = templateRepository.findAll();
        }
        return entities.stream().map(this::toDto).collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationTemplateDto getTemplateById(String templateId) {
        NotificationTemplateEntity entity = templateRepository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Notification template not found: " + templateId));
        return toDtoWithVersions(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public NotificationTemplateDto getTemplateByKey(String templateKey) {
        NotificationTemplateEntity entity = templateRepository.findByTemplateKey(templateKey)
                .orElseThrow(() -> new IllegalArgumentException("Notification template not found with key: " + templateKey));
        return toDtoWithVersions(entity);
    }

    @Override
    @Transactional
    public NotificationTemplateDto createTemplate(CreateTemplateRequest request, String performedBy) {
        if (templateRepository.findByTemplateKey(request.getTemplateKey()).isPresent()) {
            throw new IllegalArgumentException("Template with key '" + request.getTemplateKey() + "' already exists");
        }

        String templateId = "SNT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        String schemaJson = serializeSchema(request.getVariableSchema());

        NotificationTemplateEntity entity = NotificationTemplateEntity.builder()
                .templateId(templateId)
                .templateKey(request.getTemplateKey())
                .name(request.getName())
                .category(request.getCategory())
                .channel(request.getChannel() != null ? request.getChannel() : "MULTI_CHANNEL")
                .subjectTemplate(request.getSubjectTemplate())
                .titleTemplate(request.getTitleTemplate())
                .bodyTemplate(request.getBodyTemplate())
                .status("DRAFT")
                .version(1)
                .variableSchemaJson(schemaJson)
                .companyId(request.getCompanyId())
                .createdBy(performedBy)
                .updatedBy(performedBy)
                .build();

        NotificationTemplateEntity saved = templateRepository.save(entity);

        recordAudit("CREATE_TEMPLATE", "NOTIFICATION_TEMPLATE", templateId, performedBy,
                "Created template " + request.getTemplateKey() + " in DRAFT state");

        return toDto(saved);
    }

    @Override
    @Transactional
    public NotificationTemplateDto updateTemplate(String templateId, UpdateTemplateRequest request, String performedBy) {
        NotificationTemplateEntity entity = templateRepository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Notification template not found: " + templateId));

        if (request.getName() != null) entity.setName(request.getName());
        if (request.getCategory() != null) entity.setCategory(request.getCategory());
        if (request.getChannel() != null) entity.setChannel(request.getChannel());
        if (request.getSubjectTemplate() != null) entity.setSubjectTemplate(request.getSubjectTemplate());
        if (request.getTitleTemplate() != null) entity.setTitleTemplate(request.getTitleTemplate());
        if (request.getBodyTemplate() != null) entity.setBodyTemplate(request.getBodyTemplate());
        if (request.getVariableSchema() != null) {
            entity.setVariableSchemaJson(serializeSchema(request.getVariableSchema()));
        }
        entity.setUpdatedBy(performedBy);

        NotificationTemplateEntity updated = templateRepository.save(entity);

        recordAudit("UPDATE_TEMPLATE", "NOTIFICATION_TEMPLATE", templateId, performedBy,
                "Updated draft template " + entity.getTemplateKey());

        return toDto(updated);
    }

    @Override
    @Transactional
    public NotificationTemplateDto publishTemplate(String templateId, PublishTemplateRequest request, String performedBy) {
        NotificationTemplateEntity entity = templateRepository.findById(templateId)
                .orElseThrow(() -> new IllegalArgumentException("Notification template not found: " + templateId));

        int newVersionNumber = entity.getVersion() + 1;
        entity.setVersion(newVersionNumber);
        entity.setStatus("PUBLISHED");
        entity.setUpdatedBy(performedBy);
        NotificationTemplateEntity saved = templateRepository.save(entity);

        // Create immutable version snapshot
        String versionId = "SNTV-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        NotificationTemplateVersionEntity versionEntity = NotificationTemplateVersionEntity.builder()
                .versionId(versionId)
                .templateId(templateId)
                .versionNumber(newVersionNumber)
                .subjectTemplate(entity.getSubjectTemplate())
                .titleTemplate(entity.getTitleTemplate())
                .bodyTemplate(entity.getBodyTemplate())
                .variableSchemaJson(entity.getVariableSchemaJson())
                .status("PUBLISHED")
                .publishedBy(performedBy)
                .publishedAt(Instant.now())
                .build();
        versionRepository.save(versionEntity);

        recordAudit("PUBLISH_TEMPLATE", "NOTIFICATION_TEMPLATE", templateId, performedBy,
                "Published version " + newVersionNumber + " of template " + entity.getTemplateKey());

        return toDtoWithVersions(saved);
    }

    @Override
    public TemplatePreviewResponse previewTemplate(TemplatePreviewRequest request) {
        List<String> warnings = new ArrayList<>();
        List<String> errors = new ArrayList<>();

        String subjectTmpl = request.getSubjectTemplate();
        String titleTmpl = request.getTitleTemplate();
        String bodyTmpl = request.getBodyTemplate();

        if (request.getTemplateId() != null && (subjectTmpl == null || bodyTmpl == null)) {
            Optional<NotificationTemplateEntity> existing = templateRepository.findById(request.getTemplateId());
            if (existing.isPresent()) {
                if (subjectTmpl == null) subjectTmpl = existing.get().getSubjectTemplate();
                if (titleTmpl == null) titleTmpl = existing.get().getTitleTemplate();
                if (bodyTmpl == null) bodyTmpl = existing.get().getBodyTemplate();
            }
        }

        if (bodyTmpl == null || bodyTmpl.isBlank()) {
            errors.add("bodyTemplate cannot be empty");
            return TemplatePreviewResponse.builder().valid(false).errors(errors).build();
        }

        Map<String, Object> vars = request.getSampleVariables() != null ? request.getSampleVariables() : Collections.emptyMap();

        // Check for undefined variables
        List<String> subjectErrors = renderingEngine.validateVariables(subjectTmpl, vars.keySet());
        List<String> bodyErrors = renderingEngine.validateVariables(bodyTmpl, vars.keySet());
        warnings.addAll(subjectErrors);
        warnings.addAll(bodyErrors);

        String renderedSubject = renderingEngine.render(subjectTmpl, vars);
        String renderedTitle = renderingEngine.render(titleTmpl, vars);
        String renderedBody = renderingEngine.render(bodyTmpl, vars);

        return TemplatePreviewResponse.builder()
                .renderedSubject(renderedSubject)
                .renderedTitle(renderedTitle)
                .renderedBody(renderedBody)
                .valid(errors.isEmpty())
                .warnings(warnings)
                .errors(errors)
                .build();
    }

    private void recordAudit(String action, String targetType, String targetId, String performedBy, String details) {
        NotificationAuditEventEntity audit = NotificationAuditEventEntity.builder()
                .auditId("SNA-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .action(action)
                .targetType(targetType)
                .targetId(targetId)
                .performedBy(performedBy)
                .details(details)
                .createdAt(Instant.now())
                .build();
        auditEventRepository.save(audit);
    }

    private NotificationTemplateDto toDto(NotificationTemplateEntity entity) {
        return NotificationTemplateDto.builder()
                .templateId(entity.getTemplateId())
                .templateKey(entity.getTemplateKey())
                .name(entity.getName())
                .category(entity.getCategory())
                .channel(entity.getChannel())
                .subjectTemplate(entity.getSubjectTemplate())
                .titleTemplate(entity.getTitleTemplate())
                .bodyTemplate(entity.getBodyTemplate())
                .status(entity.getStatus())
                .version(entity.getVersion())
                .variableSchema(deserializeSchema(entity.getVariableSchemaJson()))
                .companyId(entity.getCompanyId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .build();
    }

    private NotificationTemplateDto toDtoWithVersions(NotificationTemplateEntity entity) {
        NotificationTemplateDto dto = toDto(entity);
        List<NotificationTemplateVersionEntity> versions = versionRepository.findByTemplateIdOrderByVersionNumberDesc(entity.getTemplateId());
        dto.setVersions(versions.stream().map(v -> NotificationTemplateVersionDto.builder()
                .versionId(v.getVersionId())
                .templateId(v.getTemplateId())
                .versionNumber(v.getVersionNumber())
                .subjectTemplate(v.getSubjectTemplate())
                .titleTemplate(v.getTitleTemplate())
                .bodyTemplate(v.getBodyTemplate())
                .variableSchema(deserializeSchema(v.getVariableSchemaJson()))
                .status(v.getStatus())
                .publishedBy(v.getPublishedBy())
                .publishedAt(v.getPublishedAt())
                .build()).collect(Collectors.toList()));
        return dto;
    }

    private String serializeSchema(List<String> schema) {
        if (schema == null) return "[]";
        try {
            return objectMapper.writeValueAsString(schema);
        } catch (Exception e) {
            return "[]";
        }
    }

    private List<String> deserializeSchema(String schemaJson) {
        if (schemaJson == null || schemaJson.isBlank()) return Collections.emptyList();
        try {
            return objectMapper.readValue(schemaJson, new TypeReference<List<String>>() {});
        } catch (Exception e) {
            return Collections.emptyList();
        }
    }
}

