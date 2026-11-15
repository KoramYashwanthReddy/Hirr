package com.hyrrapp.modules.support.quality.service.impl;

import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.CreateCalibrationSessionRequest;
import com.hyrrapp.modules.support.quality.dto.QualityCalibrationSessionDto;
import com.hyrrapp.modules.support.quality.dto.RecordCalibrationComparisonRequest;
import com.hyrrapp.modules.support.quality.entity.*;
import com.hyrrapp.modules.support.quality.repository.*;
import com.hyrrapp.modules.support.quality.service.QualityCalibrationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class QualityCalibrationServiceImpl implements QualityCalibrationService {

    private final QualityCalibrationSessionRepository sessionRepository;
    private final QualityCalibrationParticipantRepository participantRepository;
    private final QualityCalibrationComparisonRepository comparisonRepository;
    private final QualityFormRepository formRepository;
    private final QualityAuditEventRepository auditEventRepository;
    private final UserRepository userRepository;

    @Override
    @Transactional(readOnly = true)
    public Page<QualityCalibrationSessionDto> listCalibrationSessions(Pageable pageable) {
        return sessionRepository.findAllByOrderByScheduledAtDesc(pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional(readOnly = true)
    public QualityCalibrationSessionDto getCalibrationSession(String sessionId) {
        QualityCalibrationSessionEntity entity = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Calibration session not found: " + sessionId));
        return toDto(entity);
    }

    @Override
    @Transactional
    public QualityCalibrationSessionDto createCalibrationSession(CreateCalibrationSessionRequest request, UserPrincipal principal) {
        String formId = request.getFormId() != null && !request.getFormId().isBlank()
                ? request.getFormId()
                : "SQF-GENERAL-SUPPORT";

        QualityFormEntity form = formRepository.findByFormId(formId)
                .orElseThrow(() -> new IllegalArgumentException("Quality form not found: " + formId));

        String sessionId = "CAL-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        Long actorId = principal != null ? principal.getId() : 1L;

        QualityCalibrationSessionEntity session = QualityCalibrationSessionEntity.builder()
                .sessionId(sessionId)
                .title(request.getTitle())
                .description(request.getDescription())
                .scheduledAt(request.getScheduledAt() != null ? request.getScheduledAt() : LocalDateTime.now().plusDays(2))
                .status("IN_PROGRESS")
                .formId(form.getFormId())
                .formVersion(request.getFormVersion() != null ? request.getFormVersion() : form.getCurrentVersion())
                .sampleTicketReference(request.getSampleTicketReference())
                .createdById(actorId)
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        QualityCalibrationSessionEntity saved = sessionRepository.save(session);

        List<QualityCalibrationParticipantEntity> participants = new ArrayList<>();
        for (Long rId : request.getParticipantReviewerIds()) {
            String rName = userRepository.findById(rId)
                    .map(u -> (u.getFirstName() != null ? u.getFirstName() + " " : "") + (u.getLastName() != null ? u.getLastName() : ""))
                    .filter(s -> !s.isBlank())
                    .orElse("Reviewer #" + rId);

            QualityCalibrationParticipantEntity p = QualityCalibrationParticipantEntity.builder()
                    .session(saved)
                    .reviewerId(rId)
                    .reviewerName(rName)
                    .status("INVITED")
                    .build();
            participants.add(p);
        }
        participantRepository.saveAll(participants);
        saved.setParticipants(participants);

        recordAudit("CALIBRATION", sessionId, "CALIBRATION_CREATED", actorId, principal != null ? principal.getUsername() : "Admin", "Created calibration session with " + participants.size() + " reviewers");
        log.info("Created calibration session {} for sample ticket {}", sessionId, request.getSampleTicketReference());
        return toDto(saved);
    }

    @Override
    @Transactional
    public QualityCalibrationSessionDto recordComparisons(String sessionId, RecordCalibrationComparisonRequest request, UserPrincipal principal) {
        QualityCalibrationSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Calibration session not found: " + sessionId));

        comparisonRepository.deleteBySession_SessionId(sessionId);

        List<QualityCalibrationComparisonEntity> comparisons = new ArrayList<>();
        int totalComparisons = 0;
        int discrepancies = 0;

        for (var cInput : request.getComparisons()) {
            boolean disc = Boolean.TRUE.equals(cInput.getDiscrepancyFlag());
            if (disc) discrepancies++;
            totalComparisons++;

            QualityCalibrationComparisonEntity comp = QualityCalibrationComparisonEntity.builder()
                    .session(session)
                    .criterionId(cInput.getCriterionId())
                    .criterionTitle(cInput.getCriterionTitle())
                    .reviewerId(cInput.getReviewerId())
                    .responseValue(cInput.getResponseValue())
                    .awardedPoints(cInput.getAwardedPoints())
                    .discrepancyFlag(disc)
                    .build();
            comparisons.add(comp);
        }

        comparisonRepository.saveAll(comparisons);

        double agreement = 100.0;
        if (totalComparisons > 0) {
            double agreed = (double) (totalComparisons - discrepancies);
            agreement = BigDecimal.valueOf((agreed / (double) totalComparisons) * 100.0)
                    .setScale(2, RoundingMode.HALF_UP)
                    .doubleValue();
        }

        session.setAgreementPercentage(agreement);
        session.setDiscrepancySummary(discrepancies + " discrepancies detected across " + totalComparisons + " evaluated criteria");
        if (request.getOutcomeNotes() != null) {
            session.setOutcomeNotes(request.getOutcomeNotes());
        }
        session.setUpdatedAt(LocalDateTime.now());
        sessionRepository.save(session);

        return toDto(session);
    }

    @Override
    @Transactional
    public QualityCalibrationSessionDto completeCalibrationSession(String sessionId, UserPrincipal principal) {
        QualityCalibrationSessionEntity session = sessionRepository.findBySessionId(sessionId)
                .orElseThrow(() -> new IllegalArgumentException("Calibration session not found: " + sessionId));

        session.setStatus("COMPLETED");
        session.setUpdatedAt(LocalDateTime.now());
        QualityCalibrationSessionEntity saved = sessionRepository.save(session);

        Long actorId = principal != null ? principal.getId() : 1L;
        recordAudit("CALIBRATION", sessionId, "CALIBRATION_COMPLETED", actorId, principal != null ? principal.getUsername() : "Admin", "Completed calibration session. Agreement: " + session.getAgreementPercentage() + "%");
        return toDto(saved);
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        QualityAuditEventEntity event = QualityAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("CALIBRATION_LEAD")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private QualityCalibrationSessionDto toDto(QualityCalibrationSessionEntity entity) {
        List<QualityCalibrationParticipantEntity> parts = entity.getParticipants() != null && !entity.getParticipants().isEmpty()
                ? entity.getParticipants()
                : participantRepository.findBySession_SessionId(entity.getSessionId());

        return QualityCalibrationSessionDto.builder()
                .sessionId(entity.getSessionId())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .scheduledAt(entity.getScheduledAt())
                .status(entity.getStatus())
                .formId(entity.getFormId())
                .formVersion(entity.getFormVersion())
                .sampleTicketReference(entity.getSampleTicketReference())
                .agreementPercentage(entity.getAgreementPercentage())
                .discrepancySummary(entity.getDiscrepancySummary())
                .outcomeNotes(entity.getOutcomeNotes())
                .createdById(entity.getCreatedById())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .participants(parts.stream().map(p -> QualityCalibrationSessionDto.CalibrationParticipantDto.builder()
                        .reviewerId(p.getReviewerId())
                        .reviewerName(p.getReviewerName())
                        .status(p.getStatus())
                        .scoreAwarded(p.getScoreAwarded())
                        .submittedAt(p.getSubmittedAt())
                        .build()).collect(Collectors.toList()))
                .build();
    }
}

