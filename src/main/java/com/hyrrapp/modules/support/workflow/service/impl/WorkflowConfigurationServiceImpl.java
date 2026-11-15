package com.hyrrapp.modules.support.workflow.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.support.admin.dto.ConfigScopeType;
import com.hyrrapp.modules.support.admin.dto.SupportAdminAuditLogDto;
import com.hyrrapp.modules.support.admin.dto.SupportConfigurationDomain;
import com.hyrrapp.modules.support.workflow.dto.*;
import com.hyrrapp.modules.support.workflow.entity.SupportConfigurationVersionEntity;
import com.hyrrapp.modules.support.workflow.entity.SupportWorkflowConfigurationEntity;
import com.hyrrapp.modules.support.workflow.repository.SupportConfigurationVersionRepository;
import com.hyrrapp.modules.support.workflow.repository.SupportWorkflowConfigurationRepository;
import com.hyrrapp.modules.support.workflow.service.WorkflowConfigurationService;
import com.hyrrapp.modules.support.workflow.service.WorkflowConfigurationValidationService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class WorkflowConfigurationServiceImpl implements WorkflowConfigurationService {

    private final SupportWorkflowConfigurationRepository configurationRepository;
    private final SupportConfigurationVersionRepository versionRepository;
    private final WorkflowConfigurationValidationService validationService;
    private final ObjectMapper objectMapper;

    private final List<SupportAdminAuditLogDto> auditLogs = Collections.synchronizedList(new ArrayList<>());

    @PostConstruct
    public void init() {
        seedInitialAuditLogs();
    }

    private void seedInitialAuditLogs() {
        if (auditLogs.isEmpty()) {
            auditLogs.add(SupportAdminAuditLogDto.builder()
                    .id("AUD-WFC-1001")
                    .domain(SupportConfigurationDomain.SUPPORT_WORKFLOW)
                    .action("CONFIG_PUBLISH")
                    .configIdentifier("CFG-TICKET-LIFECYCLE-DEFAULT")
                    .scopeType(ConfigScopeType.GLOBAL)
                    .scopeId("GLOBAL")
                    .actorName("SYSTEM_BOOTSTRAP")
                    .actorRole("ROLE_SUPPORT_ADMIN")
                    .summary("Published baseline version 1 for Default Ticket Lifecycle & Status Transitions Workflow")
                    .diffSummary("Initial release: status state machine, auto-closure (5 days), reopen window (14 days)")
                    .recordedAt(Instant.now().minusSeconds(86400 * 3))
                    .build());

            auditLogs.add(SupportAdminAuditLogDto.builder()
                    .id("AUD-WFC-1002")
                    .domain(SupportConfigurationDomain.SUPPORT_WORKFLOW)
                    .action("CONFIG_PUBLISH")
                    .configIdentifier("CFG-SPECIALIST-ROUTING-DEFAULT")
                    .scopeType(ConfigScopeType.GLOBAL)
                    .scopeId("GLOBAL")
                    .actorName("SYSTEM_BOOTSTRAP")
                    .actorRole("ROLE_SUPPORT_ADMIN")
                    .summary("Published baseline version 1 for Global Specialist Skill-Based Routing Rules")
                    .diffSummary("Initial release: WEIGHTED_MULTI_CRITERIA algorithm, 85% overload threshold")
                    .recordedAt(Instant.now().minusSeconds(86400 * 2))
                    .build());

            auditLogs.add(SupportAdminAuditLogDto.builder()
                    .id("AUD-WFC-1003")
                    .domain(SupportConfigurationDomain.SUPPORT_WORKFLOW)
                    .action("CONFIG_PUBLISH")
                    .configIdentifier("CFG-SLA-GOVERNANCE-DEFAULT")
                    .scopeType(ConfigScopeType.GLOBAL)
                    .scopeId("GLOBAL")
                    .actorName("SYSTEM_BOOTSTRAP")
                    .actorRole("ROLE_SUPPORT_ADMIN")
                    .summary("Published baseline version 1 for Enterprise SLA Policy Governance Rules")
                    .diffSummary("Initial release: Business hours alignment, 75% breach warning threshold")
                    .recordedAt(Instant.now().minusSeconds(86400))
                    .build());
        }
    }

    @Override
    @Transactional(readOnly = true)
    public WorkflowAdminOverviewDto getOverview(String companyScope) {
        List<SupportWorkflowConfigurationEntity> all = configurationRepository.findAll();

        int total = all.size();
        int published = 0;
        int draft = 0;
        int validated = 0;
        Map<String, Integer> byType = new HashMap<>();

        for (SupportWorkflowConfigurationEntity e : all) {
            String state = e.getLifecycleState() != null ? e.getLifecycleState().toUpperCase() : "DRAFT";
            if ("PUBLISHED".equals(state)) published++;
            else if ("DRAFT".equals(state)) draft++;
            else if ("VALIDATED".equals(state)) validated++;

            String type = e.getConfigType() != null ? e.getConfigType() : "OTHER";
            byType.put(type, byType.getOrDefault(type, 0) + 1);
        }

        int totalVersions = (int) versionRepository.count();

        return WorkflowAdminOverviewDto.builder()
                .totalConfigurations(total)
                .publishedConfigurations(published)
                .draftConfigurations(draft)
                .validatedConfigurations(validated)
                .totalVersions(totalVersions)
                .totalAuditEventsRecorded(auditLogs.size())
                .configurationsByType(byType)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<WorkflowConfigurationDto> listConfigurations(String configType, String lifecycleState, String companyScope) {
        List<SupportWorkflowConfigurationEntity> list = configurationRepository.findAll();

        return list.stream()
                .filter(c -> configType == null || configType.isBlank() || configType.equalsIgnoreCase(c.getConfigType()))
                .filter(c -> lifecycleState == null || lifecycleState.isBlank() || lifecycleState.equalsIgnoreCase(c.getLifecycleState()))
                .filter(c -> isScopeMatch(c.getScopeType(), c.getScopeId(), companyScope))
                .sorted(Comparator.comparing(SupportWorkflowConfigurationEntity::getUpdatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::mapToDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<WorkflowConfigurationDto> getConfigurationById(String configId) {
        return configurationRepository.findByConfigId(configId).map(this::mapToDto);
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto createConfiguration(CreateWorkflowConfigurationRequest request, String actor) {
        if (configurationRepository.existsByConfigId(request.getConfigId())) {
            throw new BadRequestException("Configuration with ID '" + request.getConfigId() + "' already exists");
        }

        String initialPayload = request.getInitialPayload();
        if (initialPayload == null || initialPayload.isBlank()) {
            initialPayload = "{}";
        }

        SupportWorkflowConfigurationEntity entity = SupportWorkflowConfigurationEntity.builder()
                .configId(request.getConfigId().trim())
                .configType(request.getConfigType().trim())
                .name(request.getName().trim())
                .description(request.getDescription())
                .scopeType(request.getScopeType() != null ? request.getScopeType().toUpperCase() : "GLOBAL")
                .scopeId(request.getScopeId())
                .schemaVersion(request.getSchemaVersion() != null ? request.getSchemaVersion() : "1.0")
                .draftPayload(initialPayload)
                .draftRevision(1)
                .currentPublishedVersion(0)
                .lifecycleState("DRAFT")
                .createdBy(actor != null ? actor : "SYSTEM")
                .updatedBy(actor != null ? actor : "SYSTEM")
                .build();

        SupportWorkflowConfigurationEntity saved = configurationRepository.save(entity);

        recordAuditLog("CONFIG_CREATE", saved.getConfigId(), saved.getScopeType(), saved.getScopeId(),
                actor, "ROLE_SUPPORT_ADMIN",
                "Created new workflow configuration: " + saved.getName(),
                "Initial draft revision 1 created with schema " + saved.getSchemaVersion());

        log.info("Created workflow configuration {} by {}", saved.getConfigId(), actor);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto updateDraft(String configId, UpdateDraftConfigurationRequest request, String actor) {
        SupportWorkflowConfigurationEntity entity = configurationRepository.findByConfigId(configId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowConfiguration", "configId", configId));

        if (entity.getDraftRevision() != request.getExpectedRevision()) {
            recordAuditLog("CONCURRENCY_CONFLICT", configId, entity.getScopeType(), entity.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Optimistic locking revision conflict on draft update for " + configId,
                    "Expected revision " + request.getExpectedRevision() + " but current draft revision is " + entity.getDraftRevision());

            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Draft has been modified by another administrator. Current revision is " +
                            entity.getDraftRevision() + ", but your request expected revision " + request.getExpectedRevision());
        }

        entity.setDraftPayload(request.getPayload());
        entity.setDraftRevision(entity.getDraftRevision() + 1);
        entity.setLifecycleState("DRAFT");
        entity.setValidationErrors(null);
        entity.setUpdatedBy(actor != null ? actor : "SYSTEM");

        SupportWorkflowConfigurationEntity saved = configurationRepository.save(entity);

        recordAuditLog("DRAFT_UPDATE", configId, saved.getScopeType(), saved.getScopeId(),
                actor, "ROLE_SUPPORT_ADMIN",
                "Updated draft revision to " + saved.getDraftRevision() + " for " + saved.getName(),
                request.getChangeDescription() != null ? request.getChangeDescription() : "Draft content modified");

        log.info("Updated draft for configuration {} to revision {} by {}", configId, saved.getDraftRevision(), actor);
        return mapToDto(saved);
    }

    @Override
    @Transactional
    public ConfigurationValidationResultDto validateDraft(String configId, ValidateConfigurationRequest request, String actor) {
        SupportWorkflowConfigurationEntity entity = configurationRepository.findByConfigId(configId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowConfiguration", "configId", configId));

        String payloadToValidate = (request != null && request.getPayload() != null && !request.getPayload().isBlank())
                ? request.getPayload()
                : entity.getDraftPayload();

        List<ValidationErrorDetailDto> issues = validationService.validatePayload(entity.getConfigType(), payloadToValidate);
        String hash = validationService.computeValidationHash(payloadToValidate);

        boolean hasBlockingErrors = issues.stream().anyMatch(ValidationErrorDetailDto::isBlocksPublication);
        int errorCount = (int) issues.stream().filter(i -> "ERROR".equalsIgnoreCase(i.getSeverity())).count();
        int warnCount = (int) issues.stream().filter(i -> "WARNING".equalsIgnoreCase(i.getSeverity())).count();

        entity.setLastValidatedAt(LocalDateTime.now());
        entity.setLastValidatedBy(actor != null ? actor : "SYSTEM");

        if (!hasBlockingErrors) {
            entity.setLifecycleState("VALIDATED");
            entity.setValidationErrors(null);
            configurationRepository.save(entity);

            recordAuditLog("CONFIG_VALIDATE", configId, entity.getScopeType(), entity.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Validated draft revision " + entity.getDraftRevision() + " successfully",
                    "Validation hash: " + hash + " (0 errors, " + warnCount + " warnings)");

            log.info("Configuration {} draft revision {} validated successfully by {}", configId, entity.getDraftRevision(), actor);
        } else {
            try {
                entity.setValidationErrors(objectMapper.writeValueAsString(issues));
            } catch (Exception ex) {
                entity.setValidationErrors("Validation errors present");
            }
            configurationRepository.save(entity);

            recordAuditLog("VALIDATION_FAILED", configId, entity.getScopeType(), entity.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Validation failed for draft revision " + entity.getDraftRevision(),
                    errorCount + " errors encountered: " + (issues.isEmpty() ? "" : issues.get(0).getMessage()));

            log.warn("Validation failed for configuration {} with {} errors", configId, errorCount);
        }

        return ConfigurationValidationResultDto.builder()
                .configId(configId)
                .revision(entity.getDraftRevision())
                .valid(!hasBlockingErrors)
                .errorCount(errorCount)
                .warningCount(warnCount)
                .issues(issues)
                .validationHash(hash)
                .validatedAt(Instant.now())
                .summary(!hasBlockingErrors ? "Configuration draft is valid and ready for publication." : "Validation failed with " + errorCount + " blocking errors.")
                .build();
    }

    @Override
    @Transactional
    public PublishConfigurationResultDto publishConfiguration(String configId, PublishConfigurationRequest request, String actor) {
        SupportWorkflowConfigurationEntity entity = configurationRepository.findByConfigId(configId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowConfiguration", "configId", configId));

        if (entity.getDraftRevision() != request.getRevision()) {
            recordAuditLog("CONCURRENCY_CONFLICT", configId, entity.getScopeType(), entity.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Publication conflict on revision mismatch for " + configId,
                    "Submitted revision " + request.getRevision() + " does not match active draft revision " + entity.getDraftRevision());

            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "Draft has been modified since it was loaded. Expected revision " +
                            entity.getDraftRevision() + ", but requested publication of revision " + request.getRevision());
        }

        // Re-validate atomically before publishing
        List<ValidationErrorDetailDto> issues = validationService.validatePayload(entity.getConfigType(), entity.getDraftPayload());
        if (issues.stream().anyMatch(ValidationErrorDetailDto::isBlocksPublication)) {
            recordAuditLog("PUBLICATION_FAILED", configId, entity.getScopeType(), entity.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Publication blocked by validation failure",
                    "Draft contains blocking validation errors");

            throw new BadRequestException("Cannot publish invalid configuration: " +
                    issues.stream().filter(ValidationErrorDetailDto::isBlocksPublication).map(ValidationErrorDetailDto::getMessage).collect(Collectors.joining("; ")));
        }

        int previousVersion = entity.getCurrentPublishedVersion();
        int newVersion = previousVersion + 1;
        String versionId = "VER-" + configId.replace("CFG-", "") + "-" + newVersion;

        // Supersede previous published versions to ensure exactly one PUBLISHED version
        List<SupportConfigurationVersionEntity> activeVersions = versionRepository.findByConfigIdAndLifecycleState(configId, "PUBLISHED");
        for (SupportConfigurationVersionEntity v : activeVersions) {
            v.setLifecycleState("SUPERSEDED");
            versionRepository.save(v);
        }

        // Generate diff summary from previous version if it exists
        String diffSummary = null;
        if (previousVersion > 0) {
            Optional<SupportConfigurationVersionEntity> prevEntity = versionRepository.findByConfigIdAndVersionNumber(configId, previousVersion);
            if (prevEntity.isPresent()) {
                var diff = validationService.comparePayloads(configId, previousVersion, "Version " + previousVersion,
                        "Version " + newVersion, prevEntity.get().getConfigurationPayload(), entity.getDraftPayload());
                diffSummary = "Additions: " + diff.getAdditionsCount() + ", Modifications: " + diff.getModificationsCount() + ", Deletions: " + diff.getDeletionsCount();
            }
        }

        // Persist immutable published version
        SupportConfigurationVersionEntity versionEntity = SupportConfigurationVersionEntity.builder()
                .versionId(versionId)
                .configId(configId)
                .versionNumber(newVersion)
                .schemaVersion(entity.getSchemaVersion())
                .configurationPayload(entity.getDraftPayload())
                .lifecycleState("PUBLISHED")
                .changeSummary(request.getChangeSummary().trim())
                .diffSummary(diffSummary)
                .publishedBy(actor != null ? actor : "SYSTEM")
                .publishedAt(LocalDateTime.now())
                .previousVersionNumber(previousVersion > 0 ? previousVersion : null)
                .build();

        versionRepository.save(versionEntity);

        // Update root configuration entity
        entity.setCurrentPublishedVersion(newVersion);
        entity.setLifecycleState("PUBLISHED");
        entity.setUpdatedBy(actor != null ? actor : "SYSTEM");
        configurationRepository.save(entity);

        recordAuditLog("CONFIG_PUBLISH", configId, entity.getScopeType(), entity.getScopeId(),
                actor, "ROLE_SUPPORT_ADMIN",
                "Published immutable version " + newVersion + " for " + entity.getName(),
                "Change summary: " + request.getChangeSummary() + (diffSummary != null ? " (" + diffSummary + ")" : ""));

        log.info("Published configuration {} version {} by {}", configId, newVersion, actor);

        return PublishConfigurationResultDto.builder()
                .configId(configId)
                .versionNumber(newVersion)
                .versionId(versionId)
                .lifecycleState("PUBLISHED")
                .changeSummary(request.getChangeSummary())
                .publishedBy(actor)
                .publishedAt(LocalDateTime.now())
                .previousVersionNumber(previousVersion > 0 ? previousVersion : null)
                .message("Configuration version " + newVersion + " published successfully.")
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ConfigurationVersionSummaryDto> listVersions(String configId) {
        return versionRepository.findByConfigIdOrderByVersionNumberDesc(configId).stream()
                .map(this::mapToVersionSummaryDto)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConfigurationVersionDetailDto> getVersionDetail(String configId, int versionNumber) {
        return versionRepository.findByConfigIdAndVersionNumber(configId, versionNumber)
                .map(this::mapToVersionDetailDto);
    }

    @Override
    @Transactional(readOnly = true)
    public VersionComparisonResultDto compareVersions(String configId, int sourceVersion, Integer targetVersion) {
        SupportWorkflowConfigurationEntity config = configurationRepository.findByConfigId(configId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowConfiguration", "configId", configId));

        SupportConfigurationVersionEntity source = versionRepository.findByConfigIdAndVersionNumber(configId, sourceVersion)
                .orElseThrow(() -> new ResourceNotFoundException("ConfigurationVersion", "versionNumber", sourceVersion));

        String targetPayload;
        String targetDesc;

        if (targetVersion != null) {
            SupportConfigurationVersionEntity target = versionRepository.findByConfigIdAndVersionNumber(configId, targetVersion)
                    .orElseThrow(() -> new ResourceNotFoundException("ConfigurationVersion", "versionNumber", targetVersion));
            targetPayload = target.getConfigurationPayload();
            targetDesc = "Version " + target.getVersionNumber();
        } else {
            targetPayload = config.getDraftPayload();
            targetDesc = "Working Draft (Rev " + config.getDraftRevision() + ")";
        }

        return validationService.comparePayloads(
                configId,
                sourceVersion,
                "Version " + source.getVersionNumber(),
                targetDesc,
                source.getConfigurationPayload(),
                targetPayload
        );
    }

    @Override
    @Transactional
    public RestoreVersionResultDto restoreVersion(String configId, RestoreVersionRequest request, String actor) {
        SupportWorkflowConfigurationEntity config = configurationRepository.findByConfigId(configId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowConfiguration", "configId", configId));

        SupportConfigurationVersionEntity sourceVer = versionRepository.findByConfigIdAndVersionNumber(configId, request.getSourceVersionNumber())
                .orElseThrow(() -> new ResourceNotFoundException("ConfigurationVersion", "versionNumber", request.getSourceVersionNumber()));

        String sourcePayload = sourceVer.getConfigurationPayload();

        // Validate that historical payload satisfies current rules
        List<ValidationErrorDetailDto> issues = validationService.validatePayload(config.getConfigType(), sourcePayload);
        if (issues.stream().anyMatch(ValidationErrorDetailDto::isBlocksPublication)) {
            recordAuditLog("RESTORATION_BLOCKED", configId, config.getScopeType(), config.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Restoration of version " + request.getSourceVersionNumber() + " blocked by validation errors",
                    "Historical payload does not meet current schema and validation requirements");

            throw new BadRequestException("Historical version " + request.getSourceVersionNumber() +
                    " cannot be restored because it fails current validation rules: " +
                    issues.stream().filter(ValidationErrorDetailDto::isBlocksPublication).map(ValidationErrorDetailDto::getMessage).collect(Collectors.joining("; ")));
        }

        if (request.isPublishImmediately()) {
            int newVersion = config.getCurrentPublishedVersion() + 1;
            String versionId = "VER-" + configId.replace("CFG-", "") + "-" + newVersion;

            // Supersede existing published versions
            List<SupportConfigurationVersionEntity> activeVersions = versionRepository.findByConfigIdAndLifecycleState(configId, "PUBLISHED");
            for (SupportConfigurationVersionEntity v : activeVersions) {
                v.setLifecycleState("SUPERSEDED");
                versionRepository.save(v);
            }

            // Create new published version
            SupportConfigurationVersionEntity restoredVersion = SupportConfigurationVersionEntity.builder()
                    .versionId(versionId)
                    .configId(configId)
                    .versionNumber(newVersion)
                    .schemaVersion(sourceVer.getSchemaVersion())
                    .configurationPayload(sourcePayload)
                    .lifecycleState("PUBLISHED")
                    .changeSummary("Restored from version " + request.getSourceVersionNumber() + ". Justification: " + request.getJustification().trim())
                    .diffSummary("Restored snapshot of Version " + request.getSourceVersionNumber())
                    .publishedBy(actor != null ? actor : "SYSTEM")
                    .publishedAt(LocalDateTime.now())
                    .previousVersionNumber(config.getCurrentPublishedVersion() > 0 ? config.getCurrentPublishedVersion() : null)
                    .build();

            versionRepository.save(restoredVersion);

            config.setCurrentPublishedVersion(newVersion);
            config.setDraftPayload(sourcePayload);
            config.setDraftRevision(config.getDraftRevision() + 1);
            config.setLifecycleState("PUBLISHED");
            config.setUpdatedBy(actor != null ? actor : "SYSTEM");
            configurationRepository.save(config);

            recordAuditLog("CONFIG_RESTORE", configId, config.getScopeType(), config.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Restored and published configuration as version " + newVersion + " from historical version " + request.getSourceVersionNumber(),
                    "Justification: " + request.getJustification());

            log.info("Restored configuration {} as new published version {} from version {} by {}", configId, newVersion, request.getSourceVersionNumber(), actor);

            return RestoreVersionResultDto.builder()
                    .configId(configId)
                    .sourceVersionNumber(request.getSourceVersionNumber())
                    .resultingVersionNumber(newVersion)
                    .newDraftRevision(config.getDraftRevision())
                    .lifecycleState("PUBLISHED")
                    .published(true)
                    .message("Historical version " + request.getSourceVersionNumber() + " successfully restored and published as new version " + newVersion + ".")
                    .build();
        } else {
            // Restore as working draft
            config.setDraftPayload(sourcePayload);
            config.setDraftRevision(config.getDraftRevision() + 1);
            config.setLifecycleState("DRAFT");
            config.setValidationErrors(null);
            config.setUpdatedBy(actor != null ? actor : "SYSTEM");
            configurationRepository.save(config);

            recordAuditLog("CONFIG_RESTORE", configId, config.getScopeType(), config.getScopeId(),
                    actor, "ROLE_SUPPORT_ADMIN",
                    "Restored historical version " + request.getSourceVersionNumber() + " as working draft revision " + config.getDraftRevision(),
                    "Justification: " + request.getJustification());

            log.info("Restored configuration {} as draft revision {} from version {} by {}", configId, config.getDraftRevision(), request.getSourceVersionNumber(), actor);

            return RestoreVersionResultDto.builder()
                    .configId(configId)
                    .sourceVersionNumber(request.getSourceVersionNumber())
                    .resultingVersionNumber(config.getCurrentPublishedVersion())
                    .newDraftRevision(config.getDraftRevision())
                    .lifecycleState("DRAFT")
                    .published(false)
                    .message("Historical version " + request.getSourceVersionNumber() + " restored as working draft revision " + config.getDraftRevision() + ".")
                    .build();
        }
    }

    @Override
    @Transactional
    public WorkflowConfigurationDto archiveConfiguration(String configId, String actor) {
        SupportWorkflowConfigurationEntity entity = configurationRepository.findByConfigId(configId)
                .orElseThrow(() -> new ResourceNotFoundException("WorkflowConfiguration", "configId", configId));

        entity.setLifecycleState("ARCHIVED");
        entity.setUpdatedBy(actor != null ? actor : "SYSTEM");
        SupportWorkflowConfigurationEntity saved = configurationRepository.save(entity);

        List<SupportConfigurationVersionEntity> activeVersions = versionRepository.findByConfigIdAndLifecycleState(configId, "PUBLISHED");
        for (SupportConfigurationVersionEntity v : activeVersions) {
            v.setLifecycleState("ARCHIVED");
            versionRepository.save(v);
        }

        recordAuditLog("CONFIG_ARCHIVE", configId, entity.getScopeType(), entity.getScopeId(),
                actor, "ROLE_SUPPORT_ADMIN",
                "Archived configuration " + entity.getName(),
                "Lifecycle state transitioned to ARCHIVED");

        log.info("Archived configuration {} by {}", configId, actor);
        return mapToDto(saved);
    }

    @Override
    public List<SupportAdminAuditLogDto> getAuditLogs(String configId, String action, String actor, int page, int size, String companyScope) {
        synchronized (auditLogs) {
            return auditLogs.stream()
                    .filter(a -> configId == null || configId.isBlank() || configId.equalsIgnoreCase(a.getConfigIdentifier()))
                    .filter(a -> action == null || action.isBlank() || action.equalsIgnoreCase(a.getAction()))
                    .filter(a -> actor == null || actor.isBlank() || (a.getActorName() != null && a.getActorName().toLowerCase().contains(actor.toLowerCase())))
                    .filter(a -> isScopeMatch(a.getScopeType() != null ? a.getScopeType().name() : null, a.getScopeId(), companyScope))
                    .sorted(Comparator.comparing(SupportAdminAuditLogDto::getRecordedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                    .skip((long) page * size)
                    .limit(size)
                    .collect(Collectors.toList());
        }
    }

    private void recordAuditLog(String action, String configId, String scopeType, String scopeId,
                                String actorName, String actorRole, String summary, String diffSummary) {
        ConfigScopeType resolvedScope = ConfigScopeType.GLOBAL;
        if (scopeType != null) {
            try {
                resolvedScope = ConfigScopeType.valueOf(scopeType.toUpperCase());
            } catch (Exception ignored) {}
        }

        SupportAdminAuditLogDto logDto = SupportAdminAuditLogDto.builder()
                .id("AUD-WFC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .domain(SupportConfigurationDomain.SUPPORT_WORKFLOW)
                .action(action)
                .configIdentifier(configId)
                .scopeType(resolvedScope)
                .scopeId(scopeId != null ? scopeId : "GLOBAL")
                .actorName(actorName != null ? actorName : "SYSTEM")
                .actorRole(actorRole != null ? actorRole : "ROLE_SUPPORT_ADMIN")
                .summary(summary)
                .diffSummary(diffSummary)
                .recordedAt(Instant.now())
                .build();

        auditLogs.add(0, logDto);
    }

    private boolean isScopeMatch(String scopeType, String scopeId, String companyScope) {
        if (companyScope == null || companyScope.isBlank() || "GLOBAL".equalsIgnoreCase(companyScope)) {
            return true;
        }
        if ("GLOBAL".equalsIgnoreCase(scopeType)) {
            return true;
        }
        return companyScope.equalsIgnoreCase(scopeId);
    }

    private WorkflowConfigurationDto mapToDto(SupportWorkflowConfigurationEntity entity) {
        return WorkflowConfigurationDto.builder()
                .id(entity.getId())
                .configId(entity.getConfigId())
                .configType(entity.getConfigType())
                .name(entity.getName())
                .description(entity.getDescription())
                .scopeType(entity.getScopeType())
                .scopeId(entity.getScopeId())
                .currentPublishedVersion(entity.getCurrentPublishedVersion())
                .draftRevision(entity.getDraftRevision())
                .lifecycleState(entity.getLifecycleState())
                .schemaVersion(entity.getSchemaVersion())
                .draftPayload(entity.getDraftPayload())
                .lastValidatedAt(entity.getLastValidatedAt())
                .lastValidatedBy(entity.getLastValidatedBy())
                .validationErrors(entity.getValidationErrors())
                .createdBy(entity.getCreatedBy())
                .updatedBy(entity.getUpdatedBy())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .version(entity.getVersion())
                .build();
    }

    private ConfigurationVersionSummaryDto mapToVersionSummaryDto(SupportConfigurationVersionEntity entity) {
        return ConfigurationVersionSummaryDto.builder()
                .id(entity.getId())
                .versionId(entity.getVersionId())
                .configId(entity.getConfigId())
                .versionNumber(entity.getVersionNumber())
                .schemaVersion(entity.getSchemaVersion())
                .lifecycleState(entity.getLifecycleState())
                .changeSummary(entity.getChangeSummary())
                .publishedBy(entity.getPublishedBy())
                .publishedAt(entity.getPublishedAt())
                .previousVersionNumber(entity.getPreviousVersionNumber())
                .build();
    }

    private ConfigurationVersionDetailDto mapToVersionDetailDto(SupportConfigurationVersionEntity entity) {
        return ConfigurationVersionDetailDto.builder()
                .id(entity.getId())
                .versionId(entity.getVersionId())
                .configId(entity.getConfigId())
                .versionNumber(entity.getVersionNumber())
                .schemaVersion(entity.getSchemaVersion())
                .configurationPayload(entity.getConfigurationPayload())
                .lifecycleState(entity.getLifecycleState())
                .changeSummary(entity.getChangeSummary())
                .diffSummary(entity.getDiffSummary())
                .publishedBy(entity.getPublishedBy())
                .publishedAt(entity.getPublishedAt())
                .previousVersionNumber(entity.getPreviousVersionNumber())
                .build();
    }
}

