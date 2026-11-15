package com.hyrrapp.modules.support.experience.service.impl;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.experience.dto.CorrectRepeatContactRequest;
import com.hyrrapp.modules.support.experience.dto.RepeatContactDto;
import com.hyrrapp.modules.support.experience.entity.CustomerExperienceAuditEventEntity;
import com.hyrrapp.modules.support.experience.entity.RepeatContactCorrectionEntity;
import com.hyrrapp.modules.support.experience.entity.RepeatContactEntity;
import com.hyrrapp.modules.support.experience.repository.CustomerExperienceAuditEventRepository;
import com.hyrrapp.modules.support.experience.repository.RepeatContactCorrectionRepository;
import com.hyrrapp.modules.support.experience.repository.RepeatContactRepository;
import com.hyrrapp.modules.support.experience.service.RepeatContactService;
import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class RepeatContactServiceImpl implements RepeatContactService {

    private final RepeatContactRepository repeatContactRepository;
    private final RepeatContactCorrectionRepository correctionRepository;
    private final SupportTicketService ticketService;
    private final CustomerExperienceAuditEventRepository auditEventRepository;

    @Override
    @Transactional
    public RepeatContactDto detectRepeatContact(String ticketReference) {
        TicketDto currentTicket = ticketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        // 1. Idempotency Check: Don't recreate if already classified
        if (repeatContactRepository.existsBySubsequentTicketReference(ticketReference)) {
            return toDto(repeatContactRepository.findBySubsequentTicketReference(ticketReference).get());
        }

        Long customerId = currentTicket.getRequesterUserId();
        if (customerId == null) return null;

        Instant currentCreatedAt = currentTicket.getCreatedAt() != null ? currentTicket.getCreatedAt() : Instant.now();
        Instant windowStart = currentCreatedAt.minus(Duration.ofDays(14)); // 14-day default window

        // Retrieve customer tickets
        List<TicketDto> customerTickets = ticketService.getAllTickets().stream()
                .filter(t -> customerId.equals(t.getRequesterUserId()))
                .filter(t -> !ticketReference.equals(t.getPublicReference()))
                .filter(t -> t.getCreatedAt() != null && t.getCreatedAt().isAfter(windowStart) && t.getCreatedAt().isBefore(currentCreatedAt))
                .sorted(Comparator.comparing(TicketDto::getCreatedAt).reversed())
                .collect(Collectors.toList());

        if (customerTickets.isEmpty()) {
            return null; // No prior contact in window
        }

        // Evaluate candidates
        TicketDto matchedPrior = null;
        String matchingMethod = "SAME_CUSTOMER_WINDOW";
        String matchingConfidence = "MEDIUM";
        StringBuilder matchingReason = new StringBuilder();
        boolean isResolutionFailure = false;

        for (TicketDto prior : customerTickets) {
            boolean sameCategory = (currentTicket.getCategoryCode() != null && currentTicket.getCategoryCode().equalsIgnoreCase(prior.getCategoryCode())) ||
                                   (currentTicket.getCategoryName() != null && currentTicket.getCategoryName().equalsIgnoreCase(prior.getCategoryName()));
            boolean sameSubcategory = (currentTicket.getSubcategoryCode() != null && currentTicket.getSubcategoryCode().equalsIgnoreCase(prior.getSubcategoryCode()));

            if (sameCategory && sameSubcategory) {
                matchedPrior = prior;
                matchingMethod = "SAME_SUBCATEGORY_WINDOW";
                matchingConfidence = "HIGH";
                matchingReason.append("Customer submitted follow-up ticket in identical subcategory '")
                        .append(currentTicket.getSubcategoryName() != null ? currentTicket.getSubcategoryName() : currentTicket.getSubcategoryCode())
                        .append("' within 14 days.");
                break;
            } else if (sameCategory) {
                matchedPrior = prior;
                matchingMethod = "SAME_CATEGORY_WINDOW";
                matchingConfidence = "HIGH";
                matchingReason.append("Customer submitted contact in identical category '")
                        .append(currentTicket.getCategoryName() != null ? currentTicket.getCategoryName() : currentTicket.getCategoryCode())
                        .append("' within 14 days.");
                break;
            }
        }

        // If no category match, check closest prior contact
        if (matchedPrior == null) {
            matchedPrior = customerTickets.get(0);
            matchingMethod = "SAME_CUSTOMER_WINDOW";
            matchingConfidence = "MEDIUM";
            matchingReason.append("Customer submitted new support request within 14 days of prior ticket ")
                    .append(matchedPrior.getPublicReference())
                    .append(" (different category: ")
                    .append(matchedPrior.getCategoryName() != null ? matchedPrior.getCategoryName() : "General")
                    .append(" -> ")
                    .append(currentTicket.getCategoryName() != null ? currentTicket.getCategoryName() : "General")
                    .append(").");
        }

        Duration elapsed = Duration.between(matchedPrior.getCreatedAt(), currentCreatedAt);
        double elapsedHours = Math.max(0.1, elapsed.toMinutes() / 60.0);

        String repeatId = "CXRC-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        RepeatContactEntity entity = RepeatContactEntity.builder()
                .repeatId(repeatId)
                .originalTicketReference(matchedPrior.getPublicReference())
                .originalTicketId(matchedPrior.getId())
                .subsequentTicketReference(currentTicket.getPublicReference())
                .subsequentTicketId(currentTicket.getId())
                .customerId(customerId)
                .customerEmail(currentTicket.getRequesterEmail())
                .companyId(currentTicket.getCompanyId())
                .companyName(currentTicket.getRequesterName())
                .matchingMethod(matchingMethod)
                .matchingConfidence(matchingConfidence)
                .matchingReason(matchingReason.toString())
                .elapsedHours(elapsedHours)
                .policyVersion("v1.0")
                .isResolutionFailure(isResolutionFailure) // explicit: NOT automatically a failure
                .status("DETECTED")
                .detectionTimestamp(LocalDateTime.now())
                .createdAt(LocalDateTime.now())
                .updatedAt(LocalDateTime.now())
                .build();

        RepeatContactEntity saved = repeatContactRepository.save(entity);

        recordAudit("REPEAT_CONTACT", repeatId, "REPEAT_CONTACT_DETECTED", 1L, "System",
                "Detected repeat contact between " + matchedPrior.getPublicReference() + " and " + currentTicket.getPublicReference());
        log.info("Recorded repeat contact {} between {} and {} (Confidence: {})", repeatId, matchedPrior.getPublicReference(), currentTicket.getPublicReference(), matchingConfidence);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public RepeatContactDto getRepeatContact(String repeatId) {
        RepeatContactEntity entity = repeatContactRepository.findByRepeatId(repeatId)
                .or(() -> repeatContactRepository.findBySubsequentTicketReference(repeatId))
                .orElseThrow(() -> new IllegalArgumentException("Repeat contact record not found: " + repeatId));
        return toDto(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<RepeatContactDto> searchRepeatContacts(String status, String companyId, String matchingMethod, LocalDateTime start, LocalDateTime end, Pageable pageable) {
        LocalDateTime s = (start != null) ? start : LocalDateTime.now().minusDays(30);
        LocalDateTime e = (end != null) ? end : LocalDateTime.now();

        return repeatContactRepository.searchRepeatContacts(status, companyId, matchingMethod, s, e, pageable)
                .map(this::toDto);
    }

    @Override
    @Transactional
    public RepeatContactDto correctClassification(String repeatId, CorrectRepeatContactRequest request, UserPrincipal principal) {
        RepeatContactEntity entity = repeatContactRepository.findByRepeatId(repeatId)
                .orElseThrow(() -> new IllegalArgumentException("Repeat contact not found: " + repeatId));

        String origStatus = entity.getStatus();
        String origConfidence = entity.getMatchingConfidence();

        String newStatus = request.getNewStatus().toUpperCase();
        String newConfidence = (request.getNewConfidence() != null) ? request.getNewConfidence().toUpperCase() : origConfidence;

        entity.setStatus(newStatus);
        entity.setMatchingConfidence(newConfidence);
        if (request.getIsResolutionFailure() != null) {
            entity.setIsResolutionFailure(request.getIsResolutionFailure());
        }
        entity.setUpdatedAt(LocalDateTime.now());
        RepeatContactEntity saved = repeatContactRepository.save(entity);

        Long actorId = principal != null ? principal.getId() : 1L;
        String actorName = principal != null ? principal.getUsername() : "Support Lead";

        RepeatContactCorrectionEntity correction = RepeatContactCorrectionEntity.builder()
                .repeatContact(saved)
                .originalStatus(origStatus)
                .newStatus(newStatus)
                .originalConfidence(origConfidence)
                .newConfidence(newConfidence)
                .correctionReason(request.getCorrectionReason())
                .actorId(actorId)
                .actorName(actorName)
                .correctedAt(LocalDateTime.now())
                .build();
        correctionRepository.save(correction);

        recordAudit("REPEAT_CONTACT", repeatId, "CLASSIFICATION_CORRECTED", actorId, actorName,
                "Corrected status from " + origStatus + " to " + newStatus + ": " + request.getCorrectionReason());
        log.info("Corrected repeat contact {} status to {} by {}", repeatId, newStatus, actorId);

        return toDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RepeatContactDto> getRepeatHistoryForCustomer(Long customerId) {
        return repeatContactRepository.findByCustomerIdOrderByDetectionTimestampDesc(customerId).stream()
                .map(this::toDto)
                .collect(Collectors.toList());
    }

    private void recordAudit(String entityType, String entityId, String action, Long actorId, String actorName, String details) {
        CustomerExperienceAuditEventEntity event = CustomerExperienceAuditEventEntity.builder()
                .eventId("AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase())
                .entityType(entityType)
                .entityId(entityId)
                .action(action)
                .actorId(actorId)
                .actorName(actorName)
                .actorRole("SYSTEM")
                .detailsJson(details)
                .createdAt(LocalDateTime.now())
                .build();
        auditEventRepository.save(event);
    }

    private RepeatContactDto toDto(RepeatContactEntity entity) {
        List<RepeatContactDto.CorrectionDto> corrections = entity.getCorrections() != null
                ? entity.getCorrections().stream().map(c -> RepeatContactDto.CorrectionDto.builder()
                        .originalStatus(c.getOriginalStatus())
                        .newStatus(c.getNewStatus())
                        .originalConfidence(c.getOriginalConfidence())
                        .newConfidence(c.getNewConfidence())
                        .correctionReason(c.getCorrectionReason())
                        .actorId(c.getActorId())
                        .actorName(c.getActorName())
                        .correctedAt(c.getCorrectedAt())
                        .build()).collect(Collectors.toList())
                : Collections.emptyList();

        return RepeatContactDto.builder()
                .repeatId(entity.getRepeatId())
                .originalTicketReference(entity.getOriginalTicketReference())
                .originalTicketId(entity.getOriginalTicketId())
                .subsequentTicketReference(entity.getSubsequentTicketReference())
                .subsequentTicketId(entity.getSubsequentTicketId())
                .customerId(entity.getCustomerId())
                .customerEmail(entity.getCustomerEmail())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .matchingMethod(entity.getMatchingMethod())
                .matchingConfidence(entity.getMatchingConfidence())
                .matchingReason(entity.getMatchingReason())
                .elapsedHours(entity.getElapsedHours())
                .policyVersion(entity.getPolicyVersion())
                .isResolutionFailure(entity.getIsResolutionFailure())
                .status(entity.getStatus())
                .detectionTimestamp(entity.getDetectionTimestamp())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .corrections(corrections)
                .build();
    }
}

