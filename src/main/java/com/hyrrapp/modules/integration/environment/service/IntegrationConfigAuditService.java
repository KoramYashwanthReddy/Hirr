package com.hyrrapp.modules.integration.environment.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.environment.dto.ConfigAuditRecordDto;
import com.hyrrapp.modules.integration.environment.entity.IntegrationConfigAuditRecord;
import com.hyrrapp.modules.integration.environment.model.ConfigAuditOperationType;
import com.hyrrapp.modules.integration.environment.repository.IntegrationConfigAuditRecordRepository;
import com.hyrrapp.modules.integration.logs.util.IntegrationLogSanitizer;
import com.hyrrapp.modules.integration.service.IntegrationAuthorizationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class IntegrationConfigAuditService {

    private final IntegrationConfigAuditRecordRepository auditRecordRepository;
    private final IntegrationAuthorizationService authorizationService;

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void recordAudit(UserPrincipal principal,
                            ConfigAuditOperationType operationType,
                            Long environmentId,
                            Long instanceId,
                            Long configId,
                            Long promotionId,
                            String details,
                            String outcome) {
        try {
            String sanitizedDetails = IntegrationLogSanitizer.sanitize(details);
            String performer = principal != null ? principal.getEmail() : "SYSTEM";
            String role = principal != null && principal.getRole() != null ? principal.getRole().name() : "SYSTEM";

            Long companyId = principal != null ? authorizationService.resolvePrimaryCompanyId(principal) : null;
            String tenant = companyId != null
                    ? "company:" + companyId
                    : (principal != null ? "user:" + principal.getId() : "platform");

            IntegrationConfigAuditRecord record = IntegrationConfigAuditRecord.builder()
                    .operationType(operationType)
                    .environmentId(environmentId)
                    .instanceId(instanceId)
                    .configId(configId)
                    .promotionId(promotionId)
                    .performedBy(performer)
                    .userRole(role)
                    .tenantId(tenant)
                    .details(sanitizedDetails)
                    .outcome(outcome != null ? outcome : "SUCCESS")
                    .createdAt(LocalDateTime.now())
                    .build();

            auditRecordRepository.save(record);
        } catch (Exception ex) {
            log.error("Failed to record configuration audit log: {}", ex.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<ConfigAuditRecordDto> getAuditsForEnvironment(Long environmentId) {
        return auditRecordRepository.findByEnvironmentIdOrderByCreatedAtDesc(environmentId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ConfigAuditRecordDto> getAuditsForInstance(Long instanceId) {
        return auditRecordRepository.findByInstanceIdOrderByCreatedAtDesc(instanceId).stream()
                .map(this::toDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public Page<ConfigAuditRecordDto> getRecentAudits(Pageable pageable) {
        return auditRecordRepository.findAllByOrderByCreatedAtDesc(pageable)
                .map(this::toDto);
    }

    private ConfigAuditRecordDto toDto(IntegrationConfigAuditRecord record) {
        return ConfigAuditRecordDto.builder()
                .id(record.getId())
                .operationType(record.getOperationType())
                .operationDescription(record.getOperationType() != null ? record.getOperationType().getDescription() : null)
                .environmentId(record.getEnvironmentId())
                .instanceId(record.getInstanceId())
                .configId(record.getConfigId())
                .promotionId(record.getPromotionId())
                .performedBy(record.getPerformedBy())
                .userRole(record.getUserRole())
                .tenantId(record.getTenantId())
                .details(record.getDetails())
                .outcome(record.getOutcome())
                .createdAt(record.getCreatedAt())
                .build();
    }
}
