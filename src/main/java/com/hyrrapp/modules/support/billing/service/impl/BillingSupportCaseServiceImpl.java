package com.hyrrapp.modules.support.billing.service.impl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hyrrapp.common.exception.BadRequestException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.*;
import com.hyrrapp.modules.support.billing.entity.*;
import com.hyrrapp.modules.support.billing.repository.*;
import com.hyrrapp.modules.support.billing.sanitizer.BillingSecretSanitizer;
import com.hyrrapp.modules.support.billing.service.BillingSupportCaseService;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class BillingSupportCaseServiceImpl implements BillingSupportCaseService {

    private final SupportBillingCaseRepository caseRepository;
    private final SupportBillingInvestigationRepository investigationRepository;
    private final SupportBillingRefundInquiryRepository refundInquiryRepository;
    private final SupportBillingEscalationRepository escalationRepository;
    private final SupportBillingInternalNoteRepository noteRepository;
    private final SupportBillingCommunicationRepository communicationRepository;
    private final SupportBillingCaseEventRepository eventRepository;
    private final BillingSecretSanitizer sanitizer;
    private final ObjectMapper objectMapper;

    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();

    @Override
    @Transactional
    public BillingCaseResponse createCase(CreateBillingCaseRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        int currentYear = Year.now().getValue();
        long count = caseRepository.count() + 1;
        String caseId = String.format("BCASE-%d-%04d", currentYear, count);
        String caseRef = "BC-" + generateRandomString(8);

        String sanitizedTitle = sanitizer.sanitize(request.getTitle());
        String sanitizedSummary = sanitizer.sanitize(request.getSummary());

        SupportBillingCaseEntity entity = SupportBillingCaseEntity.builder()
                .caseId(caseId)
                .caseReference(caseRef)
                .ticketReference(request.getTicketReference())
                .category(request.getCategory() != null ? request.getCategory().toUpperCase() : "OTHER_BILLING_ISSUE")
                .title(sanitizedTitle)
                .summary(sanitizedSummary)
                .userId(request.getUserId())
                .userEmail(request.getUserEmail())
                .userName(request.getUserName())
                .companyId(request.getCompanyId())
                .companyName(request.getCompanyName())
                .subscriptionId(request.getSubscriptionId())
                .subscriptionReference(request.getSubscriptionReference())
                .invoiceId(request.getInvoiceId())
                .invoiceNumber(request.getInvoiceNumber())
                .transactionId(request.getTransactionId())
                .transactionNo(request.getTransactionNo())
                .status("OPEN")
                .priority(request.getPriority() != null ? request.getPriority().toUpperCase() : "MEDIUM")
                .severity(request.getSeverity() != null ? request.getSeverity().toUpperCase() : "MODERATE")
                .createdById(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .createdByName(principal != null ? principal.getUsername() : "System")
                .lastActivityAt(LocalDateTime.now())
                .slaDueAt(LocalDateTime.now().plusHours(4))
                .build();

        SupportBillingCaseEntity saved = caseRepository.save(entity);

        recordEvent(saved.getId(), "CASE_CREATED", "Billing support case created: " + saved.getTitle(), principal,
                Map.of("caseReference", saved.getCaseReference(), "category", saved.getCategory()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingCaseResponse getCaseById(Long id) {
        SupportBillingCaseEntity entity = caseRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + id));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingCaseResponse getCaseByCaseId(String caseId) {
        SupportBillingCaseEntity entity = caseRepository.findByCaseId(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with caseId: " + caseId));
        return mapToResponse(entity);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<BillingCaseResponse> searchCases(String query, String category, String status, String priority,
                                                String specialistId, Long companyId, Long userId, Pageable pageable) {
        Specification<SupportBillingCaseEntity> spec = (root, q, cb) -> {
            List<Predicate> predicates = new ArrayList<>();

            if (query != null && !query.isBlank()) {
                String pattern = "%" + query.trim().toLowerCase() + "%";
                Predicate matchRef = cb.like(cb.lower(root.get("caseReference")), pattern);
                Predicate matchCaseId = cb.like(cb.lower(root.get("caseId")), pattern);
                Predicate matchTitle = cb.like(cb.lower(root.get("title")), pattern);
                Predicate matchEmail = cb.like(cb.lower(root.get("userEmail")), pattern);
                Predicate matchCompany = cb.like(cb.lower(root.get("companyName")), pattern);
                Predicate matchSub = cb.like(cb.lower(root.get("subscriptionReference")), pattern);
                predicates.add(cb.or(matchRef, matchCaseId, matchTitle, matchEmail, matchCompany, matchSub));
            }

            if (category != null && !category.isBlank() && !"ALL".equalsIgnoreCase(category)) {
                predicates.add(cb.equal(root.get("category"), category.toUpperCase()));
            }

            if (status != null && !status.isBlank() && !"ALL".equalsIgnoreCase(status)) {
                predicates.add(cb.equal(root.get("status"), status.toUpperCase()));
            }

            if (priority != null && !priority.isBlank() && !"ALL".equalsIgnoreCase(priority)) {
                predicates.add(cb.equal(root.get("priority"), priority.toUpperCase()));
            }

            if (specialistId != null && !specialistId.isBlank()) {
                if ("UNASSIGNED".equalsIgnoreCase(specialistId)) {
                    predicates.add(cb.or(cb.isNull(root.get("assignedSpecialistId")), cb.equal(root.get("assignedSpecialistId"), "")));
                } else {
                    predicates.add(cb.equal(root.get("assignedSpecialistId"), specialistId));
                }
            }

            if (companyId != null) {
                predicates.add(cb.equal(root.get("companyId"), companyId));
            }

            if (userId != null) {
                predicates.add(cb.equal(root.get("userId"), userId));
            }

            return cb.and(predicates.toArray(new Predicate[0]));
        };

        return caseRepository.findAll(spec, pageable).map(this::mapToResponse);
    }

    @Override
    @Transactional(readOnly = true)
    public BillingCaseStatsDto getCaseStats() {
        long total = caseRepository.count();
        long open = caseRepository.countByStatus("OPEN");
        long investigating = caseRepository.countByStatus("INVESTIGATING");
        long awaitingCust = caseRepository.countByStatus("AWAITING_CUSTOMER");
        long awaitingProvider = caseRepository.countByStatus("AWAITING_PROVIDER");
        long awaitingFin = caseRepository.countByStatus("AWAITING_FINANCIAL_ACTION");
        long escalated = caseRepository.countByStatus("ESCALATED");
        long resolved = caseRepository.countByStatus("RESOLVED");
        long reopened = caseRepository.countByStatus("REOPENED");
        long unassigned = caseRepository.countUnassigned();
        long pendingRefundInquiries = refundInquiryRepository.countByInquiryStatus("SUBMITTED") +
                refundInquiryRepository.countByInquiryStatus("UNDER_REVIEW");

        Map<String, Long> statusDist = new HashMap<>();
        for (Object[] row : caseRepository.countGroupedByStatus()) {
            statusDist.put((String) row[0], (Long) row[1]);
        }

        Map<String, Long> catDist = new HashMap<>();
        for (Object[] row : caseRepository.countGroupedByCategory()) {
            catDist.put((String) row[0], (Long) row[1]);
        }

        return BillingCaseStatsDto.builder()
                .totalCases(total)
                .openCases(open)
                .investigatingCases(investigating)
                .awaitingCustomerCases(awaitingCust)
                .awaitingProviderCases(awaitingProvider)
                .awaitingFinancialActionCases(awaitingFin)
                .escalatedCases(escalated)
                .resolvedCases(resolved)
                .reopenedCases(reopened)
                .unassignedCases(unassigned)
                .pendingRefundInquiries(pendingRefundInquiries)
                .statusDistribution(statusDist)
                .categoryDistribution(catDist)
                .build();
    }

    @Override
    @Transactional
    public BillingCaseResponse assignCase(Long caseId, AssignBillingCaseRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity entity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        entity.setAssignedSpecialistId(request.getSpecialistId());
        entity.setAssignedSpecialistName(request.getSpecialistName());
        if (request.getTeamId() != null) {
            entity.setAssignedTeamId(request.getTeamId());
            entity.setAssignedTeamName(request.getTeamName());
        }

        if ("OPEN".equals(entity.getStatus())) {
            entity.setStatus("ASSIGNED");
        }
        entity.setLastActivityAt(LocalDateTime.now());

        SupportBillingCaseEntity saved = caseRepository.save(entity);

        recordEvent(saved.getId(), "SPECIALIST_ASSIGNED", "Case assigned to " + request.getSpecialistName(), principal,
                Map.of("specialistId", request.getSpecialistId(), "specialistName", request.getSpecialistName()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public BillingCaseResponse transitionStatus(Long caseId, TransitionBillingCaseRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity entity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        String oldStatus = entity.getStatus();
        String target = request.getTargetStatus().toUpperCase();

        validateTransition(oldStatus, target);

        entity.setStatus(target);
        entity.setLastActivityAt(LocalDateTime.now());

        SupportBillingCaseEntity saved = caseRepository.save(entity);

        recordEvent(saved.getId(), "STATUS_CHANGED", "Status changed from " + oldStatus + " to " + target, principal,
                Map.of("oldStatus", oldStatus, "newStatus", target, "reason", request.getReason() != null ? request.getReason() : ""));

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public BillingCaseResponse resolveCase(Long caseId, ResolveBillingCaseRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity entity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        if ("RESOLVED".equals(entity.getStatus()) || "CLOSED".equals(entity.getStatus())) {
            throw new BadRequestException("Case is already in resolved/closed status");
        }

        String sanitizedNotes = sanitizer.sanitize(request.getNotes());

        entity.setStatus("RESOLVED");
        entity.setResolutionOutcome(request.getOutcome().toUpperCase());
        entity.setResolutionNotes(sanitizedNotes);
        entity.setResolvedById(principal != null ? String.valueOf(principal.getId()) : "SYSTEM");
        entity.setResolvedByName(principal != null ? principal.getUsername() : "System");
        entity.setResolvedAt(LocalDateTime.now());
        entity.setLastActivityAt(LocalDateTime.now());

        SupportBillingCaseEntity saved = caseRepository.save(entity);

        recordEvent(saved.getId(), "RESOLVED", "Case resolved with outcome: " + entity.getResolutionOutcome(), principal,
                Map.of("outcome", entity.getResolutionOutcome()));

        return mapToResponse(saved);
    }

    @Override
    @Transactional
    public BillingCaseResponse reopenCase(Long caseId, ReopenBillingCaseRequest request, UserPrincipal principal) {
        checkAuditorMutation(principal);

        SupportBillingCaseEntity entity = caseRepository.findById(caseId)
                .orElseThrow(() -> new ResourceNotFoundException("Billing case not found with id: " + caseId));

        if (!"RESOLVED".equals(entity.getStatus()) && !"CLOSED".equals(entity.getStatus())) {
            throw new BadRequestException("Only resolved or closed cases can be reopened");
        }

        String sanitizedReason = sanitizer.sanitize(request.getReason());

        entity.setStatus("REOPENED");
        entity.setLastActivityAt(LocalDateTime.now());

        SupportBillingCaseEntity saved = caseRepository.save(entity);

        recordEvent(saved.getId(), "REOPENED", "Case reopened: " + sanitizedReason, principal,
                Map.of("reason", sanitizedReason, "notes", request.getNotes() != null ? sanitizer.sanitize(request.getNotes()) : ""));

        return mapToResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<BillingCaseEventResponse> getCaseEvents(Long caseId) {
        return eventRepository.findByCaseIdOrderByCreatedAtDesc(caseId).stream()
                .map(e -> BillingCaseEventResponse.builder()
                        .id(e.getId())
                        .caseId(e.getCaseId())
                        .eventType(e.getEventType())
                        .description(e.getDescription())
                        .actorId(e.getActorId())
                        .actorName(e.getActorName())
                        .metadataJson(e.getMetadataJson())
                        .createdAt(e.getCreatedAt())
                        .build())
                .toList();
    }

    private void validateTransition(String from, String to) {
        Set<String> validTargets = switch (from) {
            case "OPEN" -> Set.of("ASSIGNED", "INVESTIGATING", "AWAITING_CUSTOMER", "ESCALATED", "RESOLVED", "CLOSED");
            case "ASSIGNED" -> Set.of("INVESTIGATING", "AWAITING_CUSTOMER", "AWAITING_PROVIDER", "AWAITING_FINANCIAL_ACTION", "ESCALATED", "RESOLVED");
            case "INVESTIGATING" -> Set.of("AWAITING_CUSTOMER", "AWAITING_PROVIDER", "AWAITING_FINANCIAL_ACTION", "ESCALATED", "RESOLUTION_PROPOSED", "RESOLVED");
            case "AWAITING_CUSTOMER", "AWAITING_PROVIDER", "AWAITING_FINANCIAL_ACTION" -> Set.of("INVESTIGATING", "ESCALATED", "RESOLUTION_PROPOSED", "RESOLVED", "CLOSED");
            case "ESCALATED" -> Set.of("INVESTIGATING", "RESOLUTION_PROPOSED", "RESOLVED");
            case "RESOLUTION_PROPOSED" -> Set.of("INVESTIGATING", "RESOLVED", "AWAITING_CUSTOMER");
            case "RESOLVED" -> Set.of("REOPENED", "CLOSED");
            case "REOPENED" -> Set.of("ASSIGNED", "INVESTIGATING", "ESCALATED");
            case "CLOSED" -> Set.of("REOPENED");
            default -> Set.of("INVESTIGATING", "OPEN", "RESOLVED");
        };

        if (!validTargets.contains(to)) {
            throw new BadRequestException("Invalid lifecycle transition from " + from + " to " + to);
        }
    }

    private void checkAuditorMutation(UserPrincipal principal) {
        if (principal != null && principal.getAuthorities() != null) {
            boolean hasAuditor = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_AUDITOR") ||
                                   a.getAuthority().equals("ROLE_SUPPORT_QUALITY_AUDITOR"));
            boolean hasPrivileged = principal.getAuthorities().stream()
                    .anyMatch(a -> a.getAuthority().equals("ROLE_SUPPORT_ADMIN") ||
                                   a.getAuthority().equals("ROLE_ADMIN") ||
                                   a.getAuthority().equals("ROLE_SUPER_ADMIN") ||
                                   a.getAuthority().equals("ROLE_SUPPORT_MANAGER"));
            if (hasAuditor && !hasPrivileged) {
                log.warn("Auditor Zero-Mutation Guard: Auditor attempted mutation in BillingSupportCaseService");
                throw new AccessDeniedException("Auditor Zero-Mutation Guard: Read-only access enforced for auditor roles");
            }
        }
    }

    private void recordEvent(Long caseId, String eventType, String description, UserPrincipal principal, Map<String, Object> meta) {
        String metaJson = null;
        if (meta != null) {
            try {
                metaJson = objectMapper.writeValueAsString(meta);
            } catch (Exception ignored) {}
        }

        SupportBillingCaseEventEntity event = SupportBillingCaseEventEntity.builder()
                .caseId(caseId)
                .eventType(eventType)
                .description(description)
                .actorId(principal != null ? String.valueOf(principal.getId()) : "SYSTEM")
                .actorName(principal != null ? principal.getUsername() : "System")
                .metadataJson(metaJson)
                .build();

        eventRepository.save(event);
    }

    private BillingCaseResponse mapToResponse(SupportBillingCaseEntity entity) {
        long invCount = investigationRepository.countByCaseId(entity.getId());
        long rfiCount = refundInquiryRepository.findByCaseIdOrderByCreatedAtDesc(entity.getId()).size();
        long escCount = escalationRepository.findByCaseIdOrderByCreatedAtDesc(entity.getId()).size();
        long noteCount = noteRepository.countByCaseId(entity.getId());
        long commCount = communicationRepository.countByCaseId(entity.getId());

        return BillingCaseResponse.builder()
                .id(entity.getId())
                .caseId(entity.getCaseId())
                .caseReference(entity.getCaseReference())
                .ticketReference(entity.getTicketReference())
                .category(entity.getCategory())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .userId(entity.getUserId())
                .userEmail(entity.getUserEmail())
                .userName(entity.getUserName())
                .companyId(entity.getCompanyId())
                .companyName(entity.getCompanyName())
                .subscriptionId(entity.getSubscriptionId())
                .subscriptionReference(entity.getSubscriptionReference())
                .invoiceId(entity.getInvoiceId())
                .invoiceNumber(entity.getInvoiceNumber())
                .transactionId(entity.getTransactionId())
                .transactionNo(entity.getTransactionNo())
                .status(entity.getStatus())
                .priority(entity.getPriority())
                .severity(entity.getSeverity())
                .assignedSpecialistId(entity.getAssignedSpecialistId())
                .assignedSpecialistName(entity.getAssignedSpecialistName())
                .assignedTeamId(entity.getAssignedTeamId())
                .assignedTeamName(entity.getAssignedTeamName())
                .resolutionOutcome(entity.getResolutionOutcome())
                .resolutionNotes(entity.getResolutionNotes())
                .resolvedById(entity.getResolvedById())
                .resolvedByName(entity.getResolvedByName())
                .resolvedAt(entity.getResolvedAt())
                .escalationReason(entity.getEscalationReason())
                .escalatedToTeam(entity.getEscalatedToTeam())
                .escalatedAt(entity.getEscalatedAt())
                .lastActivityAt(entity.getLastActivityAt())
                .slaDueAt(entity.getSlaDueAt())
                .createdById(entity.getCreatedById())
                .createdByName(entity.getCreatedByName())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .investigationCount(invCount)
                .refundInquiryCount(rfiCount)
                .escalationCount(escCount)
                .internalNoteCount(noteCount)
                .communicationCount(commCount)
                .build();
    }

    private String generateRandomString(int length) {
        StringBuilder sb = new StringBuilder(length);
        for (int i = 0; i < length; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}

