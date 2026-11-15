package com.hyrrapp.modules.jobs.postlaunch.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.jobs.postlaunch.dto.CreateDefectRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.DefectAuditDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.DefectDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.UpdateDefectStatusRequest;
import com.hyrrapp.modules.jobs.postlaunch.entity.TrustedJobSearchDefectAuditEntity;
import com.hyrrapp.modules.jobs.postlaunch.entity.TrustedJobSearchDefectEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectSeverity;
import com.hyrrapp.modules.jobs.postlaunch.enums.DefectStatus;
import com.hyrrapp.modules.jobs.postlaunch.repository.TrustedJobSearchDefectAuditRepository;
import com.hyrrapp.modules.jobs.postlaunch.repository.TrustedJobSearchDefectRepository;
import com.hyrrapp.modules.jobs.postlaunch.service.TrustedJobSearchDefectService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
public class TrustedJobSearchDefectServiceImpl implements TrustedJobSearchDefectService {

    private final TrustedJobSearchDefectRepository defectRepository;
    private final TrustedJobSearchDefectAuditRepository auditRepository;

    @Override
    @Transactional
    public DefectDto createDefect(CreateDefectRequest request, String reporterEmail) {
        String defectRef = "DEF-" + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE) + "-"
                + UUID.randomUUID().toString().substring(0, 6).toUpperCase();

        TrustedJobSearchDefectEntity entity = TrustedJobSearchDefectEntity.builder()
                .defectRef(defectRef)
                .title(request.getTitle().trim())
                .description(SensitiveDataRedactor.redact(request.getDescription().trim()))
                .category(request.getCategory())
                .severity(request.getSeverity())
                .priority(request.getPriority())
                .affectedModule(request.getAffectedModule().trim())
                .environment(request.getEnvironment() != null ? request.getEnvironment().trim() : "PRODUCTION")
                .reproductionSteps(request.getReproductionSteps() != null ? SensitiveDataRedactor.redact(request.getReproductionSteps().trim()) : null)
                .expectedBehavior(request.getExpectedBehavior() != null ? SensitiveDataRedactor.redact(request.getExpectedBehavior().trim()) : null)
                .actualBehavior(request.getActualBehavior() != null ? SensitiveDataRedactor.redact(request.getActualBehavior().trim()) : null)
                .evidenceReference(request.getEvidenceReference() != null ? request.getEvidenceReference().trim() : null)
                .reporterEmail(reporterEmail != null ? reporterEmail : "admin@hyrrapp.com")
                .assignedTo(request.getAssignedTo() != null ? request.getAssignedTo().trim() : null)
                .status(DefectStatus.OPEN)
                .build();

        TrustedJobSearchDefectEntity saved = defectRepository.save(entity);

        auditRepository.save(TrustedJobSearchDefectAuditEntity.builder()
                .defectId(saved.getId())
                .fromStatus(null)
                .toStatus(DefectStatus.OPEN)
                .changedBy(entity.getReporterEmail())
                .actionNote("Defect recorded in system")
                .build());

        log.info("[DEFECT] Defect created {} severity={} priority={}", saved.getDefectRef(), saved.getSeverity(), saved.getPriority());
        return mapToDto(saved, List.of());
    }

    @Override
    @Transactional(readOnly = true)
    public DefectDto getDefectByRef(String defectRef) {
        TrustedJobSearchDefectEntity entity = defectRepository.findByDefectRef(defectRef)
                .orElseThrow(() -> new ResourceNotFoundException("Defect not found with ref: " + defectRef));

        List<DefectAuditDto> audits = auditRepository.findByDefectIdOrderByCreatedAtDesc(entity.getId()).stream()
                .map(this::mapAuditToDto)
                .toList();

        return mapToDto(entity, audits);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<DefectDto> getDefects(DefectStatus status, DefectSeverity severity, Pageable pageable) {
        Page<TrustedJobSearchDefectEntity> page;
        if (status != null) {
            page = defectRepository.findByStatus(status, pageable);
        } else if (severity != null) {
            page = defectRepository.findBySeverity(severity, pageable);
        } else {
            page = defectRepository.findAll(pageable);
        }
        return page.map(e -> mapToDto(e, List.of()));
    }

    @Override
    @Transactional
    public DefectDto updateDefectStatus(String defectRef, UpdateDefectStatusRequest request, String actorEmail) {
        TrustedJobSearchDefectEntity entity = defectRepository.findByDefectRef(defectRef)
                .orElseThrow(() -> new ResourceNotFoundException("Defect not found with ref: " + defectRef));

        DefectStatus current = entity.getStatus();
        DefectStatus target = request.getTargetStatus();

        if (!current.canTransitionTo(target)) {
            throw new IllegalArgumentException("Invalid defect status transition from " + current + " to " + target);
        }

        // Verification requirement: cannot verify or close without verification evidence
        if (target == DefectStatus.VERIFIED || target == DefectStatus.CLOSED) {
            if (request.getVerificationNotes() == null || request.getVerificationNotes().trim().isEmpty()) {
                throw new IllegalArgumentException("Verification notes and test evidence are mandatory before transitioning to " + target);
            }
        }

        entity.setStatus(target);
        if (request.getResolutionDetails() != null) {
            entity.setResolutionDetails(SensitiveDataRedactor.redact(request.getResolutionDetails().trim()));
        }
        if (request.getVerificationNotes() != null) {
            entity.setVerificationNotes(SensitiveDataRedactor.redact(request.getVerificationNotes().trim()));
        }

        if (target == DefectStatus.VERIFIED) {
            entity.setVerifiedBy(actorEmail != null ? actorEmail : "admin@hyrrapp.com");
            entity.setVerifiedAt(LocalDateTime.now());
        } else if (target == DefectStatus.CLOSED) {
            entity.setClosedAt(LocalDateTime.now());
        }

        TrustedJobSearchDefectEntity updated = defectRepository.save(entity);

        auditRepository.save(TrustedJobSearchDefectAuditEntity.builder()
                .defectId(updated.getId())
                .fromStatus(current)
                .toStatus(target)
                .changedBy(actorEmail != null ? actorEmail : "admin@hyrrapp.com")
                .actionNote(request.getResolutionDetails() != null ? request.getResolutionDetails() : "Status updated to " + target)
                .build());

        log.info("[DEFECT] Defect {} transitioned from {} to {} by {}", defectRef, current, target, actorEmail);

        List<DefectAuditDto> audits = auditRepository.findByDefectIdOrderByCreatedAtDesc(updated.getId()).stream()
                .map(this::mapAuditToDto)
                .toList();

        return mapToDto(updated, audits);
    }

    private DefectDto mapToDto(TrustedJobSearchDefectEntity e, List<DefectAuditDto> audits) {
        return DefectDto.builder()
                .id(e.getId())
                .defectRef(e.getDefectRef())
                .title(e.getTitle())
                .description(e.getDescription())
                .category(e.getCategory())
                .severity(e.getSeverity())
                .priority(e.getPriority())
                .affectedModule(e.getAffectedModule())
                .environment(e.getEnvironment())
                .reproductionSteps(e.getReproductionSteps())
                .expectedBehavior(e.getExpectedBehavior())
                .actualBehavior(e.getActualBehavior())
                .evidenceReference(e.getEvidenceReference())
                .reporterEmail(e.getReporterEmail())
                .assignedTo(e.getAssignedTo())
                .status(e.getStatus())
                .resolutionDetails(e.getResolutionDetails())
                .verificationNotes(e.getVerificationNotes())
                .verifiedBy(e.getVerifiedBy())
                .verifiedAt(e.getVerifiedAt())
                .closedAt(e.getClosedAt())
                .version(e.getVersion())
                .createdAt(e.getCreatedAt())
                .updatedAt(e.getUpdatedAt())
                .auditHistory(audits)
                .build();
    }

    private DefectAuditDto mapAuditToDto(TrustedJobSearchDefectAuditEntity a) {
        return DefectAuditDto.builder()
                .id(a.getId())
                .fromStatus(a.getFromStatus())
                .toStatus(a.getToStatus())
                .changedBy(a.getChangedBy())
                .actionNote(a.getActionNote())
                .createdAt(a.getCreatedAt())
                .build();
    }
}

