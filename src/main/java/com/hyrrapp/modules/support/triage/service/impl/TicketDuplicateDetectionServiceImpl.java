package com.hyrrapp.modules.support.triage.service.impl;

import com.hyrrapp.modules.support.ticket.dto.TicketDto;
import com.hyrrapp.modules.support.ticket.service.SupportTicketService;
import com.hyrrapp.modules.support.triage.dto.ReviewDuplicateCandidateRequest;
import com.hyrrapp.modules.support.triage.dto.TicketDuplicateCandidateResponse;
import com.hyrrapp.modules.support.triage.entity.TicketDuplicateCandidateEntity;
import com.hyrrapp.modules.support.triage.entity.TicketTriageAuditLogEntity;
import com.hyrrapp.modules.support.triage.repository.TicketDuplicateCandidateRepository;
import com.hyrrapp.modules.support.triage.repository.TicketTriageAuditLogRepository;
import com.hyrrapp.modules.support.triage.service.TicketDuplicateDetectionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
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
public class TicketDuplicateDetectionServiceImpl implements TicketDuplicateDetectionService {

    private final TicketDuplicateCandidateRepository candidateRepository;
    private final TicketTriageAuditLogRepository auditLogRepository;
    private final SupportTicketService supportTicketService;

    @Override
    @Transactional
    public List<TicketDuplicateCandidateResponse> detectDuplicates(String ticketReference, String actorUserId, String actorRole) {
        log.info("Running duplicate detection for ticket: {} by actor: {}", ticketReference, actorUserId);
        TicketDto sourceTicket = supportTicketService.findTicketByReference(ticketReference)
                .orElseThrow(() -> new IllegalArgumentException("Ticket not found: " + ticketReference));

        // Bounded search within tenant scope using getAllTickets()
        List<TicketDto> peers = supportTicketService.getAllTickets().stream()
                .filter(t -> sourceTicket.getCompanyId() == null || sourceTicket.getCompanyId().equalsIgnoreCase(t.getCompanyId()))
                .limit(50)
                .collect(Collectors.toList());
        String sourceSubject = normalize(sourceTicket.getSubject());
        String sourceDesc = normalize(sourceTicket.getDescription());
        Set<String> sourceTokens = extractTokens(sourceSubject + " " + sourceDesc);

        List<TicketDuplicateCandidateEntity> generatedCandidates = new ArrayList<>();

        for (TicketDto candidate : peers) {
            if (candidate.getId().equals(sourceTicket.getId())) {
                continue; // Skip self
            }

            // Tenant isolation guard: Strictly cannot compare tickets across different companies
            if (sourceTicket.getCompanyId() != null && candidate.getCompanyId() != null &&
                    !sourceTicket.getCompanyId().equalsIgnoreCase(candidate.getCompanyId())) {
                continue;
            }

            String candidateSubject = normalize(candidate.getSubject());
            String candidateDesc = normalize(candidate.getDescription());
            Set<String> candidateTokens = extractTokens(candidateSubject + " " + candidateDesc);

            double jaccard = calculateJaccardSimilarity(sourceTokens, candidateTokens);

            if (jaccard >= 0.25) { // Minimum threshold for candidate inclusion
                String matchType;
                if (jaccard >= 0.70) {
                    matchType = "STRONG_DUPLICATE";
                } else if (jaccard >= 0.45) {
                    matchType = "POSSIBLE_RELATED";
                } else {
                    matchType = "WEAK_MATCH";
                }

                BigDecimal score = BigDecimal.valueOf(jaccard).setScale(4, RoundingMode.HALF_UP);
                String factors = String.format("{\"tokenOverlap\":%.2f,\"sharedCategory\":%b}",
                        jaccard, Objects.equals(sourceTicket.getCategoryId(), candidate.getCategoryId()));

                Optional<TicketDuplicateCandidateEntity> existingOpt = candidateRepository
                        .findBySourceTicketIdAndCandidateTicketId(sourceTicket.getId(), candidate.getId());

                TicketDuplicateCandidateEntity entity;
                if (existingOpt.isPresent()) {
                    entity = existingOpt.get();
                    entity.setSimilarityScore(score);
                    entity.setMatchType(matchType);
                    entity.setSimilarityFactors(factors);
                } else {
                    entity = TicketDuplicateCandidateEntity.builder()
                            .sourceTicketId(sourceTicket.getId())
                            .sourceTicketReference(sourceTicket.getPublicReference())
                            .candidateTicketId(candidate.getId())
                            .candidateTicketReference(candidate.getPublicReference())
                            .companyId(sourceTicket.getCompanyId())
                            .similarityScore(score)
                            .matchType(matchType)
                            .similarityFactors(factors)
                            .matchRationale("Tokens matched across subject and issue description.")
                            .status("DETECTED")
                            .build();
                }

                generatedCandidates.add(candidateRepository.save(entity));
            }
        }

        auditLogRepository.save(TicketTriageAuditLogEntity.builder()
                .ticketReference(sourceTicket.getPublicReference())
                .actionType("DUPLICATE_CHECK_RUN")
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .details("Duplicate detection completed; found " + generatedCandidates.size() + " candidates.")
                .build());

        return generatedCandidates.stream()
                .sorted(Comparator.comparing(TicketDuplicateCandidateEntity::getSimilarityScore).reversed())
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional(readOnly = true)
    public List<TicketDuplicateCandidateResponse> getDuplicateCandidates(String ticketReference) {
        return candidateRepository.findBySourceTicketReferenceOrderBySimilarityScoreDesc(ticketReference).stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public TicketDuplicateCandidateResponse reviewCandidate(
            String ticketReference,
            Long candidateId,
            ReviewDuplicateCandidateRequest request,
            String actorUserId,
            String actorRole
    ) {
        TicketDuplicateCandidateEntity candidate = candidateRepository.findById(candidateId)
                .orElseThrow(() -> new IllegalArgumentException("Candidate not found: " + candidateId));

        if (!candidate.getSourceTicketReference().equalsIgnoreCase(ticketReference)) {
            throw new IllegalArgumentException("Ticket reference mismatch.");
        }

        String decision = request.getDecision().toUpperCase();
        if (!List.of("CONFIRMED_DUPLICATE", "NOT_DUPLICATE", "DISMISSED").contains(decision)) {
            throw new IllegalArgumentException("Invalid review decision: " + decision);
        }

        // Invariant: Confirming a duplicate relationship does NOT auto-merge or auto-close tickets!
        candidate.setStatus(decision);
        candidate.setReviewedByUserId(actorUserId);
        candidate.setReviewedAt(LocalDateTime.now());
        candidate.setReviewNotes(request.getReviewNotes());

        TicketDuplicateCandidateEntity saved = candidateRepository.save(candidate);

        auditLogRepository.save(TicketTriageAuditLogEntity.builder()
                .ticketReference(ticketReference)
                .actionType("DUPLICATE_REVIEWED")
                .actorUserId(actorUserId)
                .actorRole(actorRole)
                .details("Duplicate candidate " + candidate.getCandidateTicketReference() + " marked as " + decision)
                .build());

        return mapToResponse(saved);
    }

    private String normalize(String text) {
        if (text == null) return "";
        return text.toLowerCase().replaceAll("[^a-zA-Z0-9\\s]", " ").trim();
    }

    private Set<String> extractTokens(String text) {
        if (text == null || text.isBlank()) return Collections.emptySet();
        return Arrays.stream(text.split("\\s+"))
                .filter(t -> t.length() > 2)
                .collect(Collectors.toSet());
    }

    private double calculateJaccardSimilarity(Set<String> set1, Set<String> set2) {
        if (set1.isEmpty() || set2.isEmpty()) return 0.0;
        Set<String> intersection = new HashSet<>(set1);
        intersection.retainAll(set2);
        Set<String> union = new HashSet<>(set1);
        union.addAll(set2);
        return (double) intersection.size() / (double) union.size();
    }

    private TicketDuplicateCandidateResponse mapToResponse(TicketDuplicateCandidateEntity entity) {
        // Fetch candidate subject & status safely
        String subject = "Related Ticket Summary";
        String status = "OPEN";
        try {
            if (entity.getCandidateTicketReference() != null) {
                TicketDto cand = supportTicketService.findTicketByReference(entity.getCandidateTicketReference()).orElse(null);
                if (cand != null) {
                    subject = cand.getSubject();
                    status = cand.getStatus();
                }
            }
        } catch (Exception ignored) {}

        return TicketDuplicateCandidateResponse.builder()
                .id(entity.getId())
                .sourceTicketId(entity.getSourceTicketId())
                .sourceTicketReference(entity.getSourceTicketReference())
                .candidateTicketId(entity.getCandidateTicketId())
                .candidateTicketReference(entity.getCandidateTicketReference())
                .candidateSubject(subject)
                .candidateStatus(status)
                .companyId(entity.getCompanyId())
                .similarityScore(entity.getSimilarityScore())
                .matchType(entity.getMatchType())
                .similarityFactors(entity.getSimilarityFactors())
                .matchRationale(entity.getMatchRationale())
                .status(entity.getStatus())
                .reviewedByUserId(entity.getReviewedByUserId())
                .reviewedAt(entity.getReviewedAt())
                .reviewNotes(entity.getReviewNotes())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
