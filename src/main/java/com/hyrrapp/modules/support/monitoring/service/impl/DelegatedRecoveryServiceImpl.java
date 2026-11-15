package com.hyrrapp.modules.support.monitoring.service.impl;

import com.hyrrapp.modules.support.monitoring.adapter.AutomationSourceAdapter;
import com.hyrrapp.modules.support.monitoring.dto.*;
import com.hyrrapp.modules.support.monitoring.entity.InvestigationAuditEventEntity;
import com.hyrrapp.modules.support.monitoring.repository.InvestigationAuditEventRepository;
import com.hyrrapp.modules.support.monitoring.service.DelegatedRecoveryService;
import com.hyrrapp.modules.support.monitoring.service.FailureInvestigationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class DelegatedRecoveryServiceImpl implements DelegatedRecoveryService {

    private final List<AutomationSourceAdapter> sourceAdapters;
    private final InvestigationAuditEventRepository auditRepository;
    private final FailureInvestigationService investigationService;

    @Override
    @Transactional
    public RecoveryResultDto executeRecovery(RecoveryRequestDto request, String performedBy) {
        AutomationSourceAdapter targetAdapter = sourceAdapters.stream()
                .filter(a -> a.getSource().name().equalsIgnoreCase(request.getSourceModule()))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown or unsupported source module: " + request.getSourceModule()));

        if (!targetAdapter.supportsRecovery()) {
            throw new UnsupportedOperationException("Source module " + request.getSourceModule() + " does not support automated recovery");
        }

        RecoveryResultDto result = targetAdapter.executeRecovery(request, performedBy);

        // Record audit trail
        String invId = request.getInvestigationId() != null ? request.getInvestigationId() : "N/A";
        InvestigationAuditEventEntity audit = InvestigationAuditEventEntity.builder()
                .auditId("AUD-REC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .investigationId(invId)
                .action("RECOVERY_DELEGATED")
                .performedBy(performedBy)
                .details("Executed " + request.getRecoveryAction() + " on " + request.getSourceModule() + " record " + request.getSourceRecordId() + ": outcome=" + result.getOutcomeStatus())
                .createdAt(Instant.now())
                .build();
        auditRepository.save(audit);

        // If linked to an open investigation, append a note
        if (request.getInvestigationId() != null && !request.getInvestigationId().isBlank() && !"N/A".equals(request.getInvestigationId())) {
            try {
                investigationService.addNote(request.getInvestigationId(), AddInvestigationNoteRequest.builder()
                        .noteType("MITIGATION")
                        .content("Delegated recovery executed by " + performedBy + ": " + request.getRecoveryAction() + " -> " + result.getMessage())
                        .build(), performedBy);
            } catch (Exception e) {
                log.warn("Failed to attach recovery note to investigation {}: {}", request.getInvestigationId(), e.getMessage());
            }
        }

        return result;
    }
}

