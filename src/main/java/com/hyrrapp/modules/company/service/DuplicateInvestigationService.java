package com.hyrrapp.modules.company.service;

import com.hyrrapp.common.exception.DuplicateInvestigationTransitionException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.UnauthorizedException;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.entity.User;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.company.dto.*;
import com.hyrrapp.modules.company.entity.*;
import com.hyrrapp.modules.company.repository.CompanyDuplicateInvestigationRepository;
import com.hyrrapp.modules.company.repository.CompanyVerificationCaseRepository;
import com.hyrrapp.modules.company.repository.VerificationAuditEventRepository;
import com.hyrrapp.modules.superadmin.entity.Company;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class DuplicateInvestigationService {

    private final CompanyDuplicateInvestigationRepository investigationRepository;
    private final CompanyVerificationCaseRepository caseRepository;
    private final UserRepository userRepository;
    private final VerificationAuditEventRepository auditEventRepository;

    @Transactional
    public CompanyDuplicateInvestigation recordInvestigationIfApplicable(
            CompanyVerificationCase vCase,
            Company candidateCompany,
            CompanyDuplicateDetectionEngine.DetectionResult detectionResult) {

        if (detectionResult == null || detectionResult.getConfidence() == DuplicateMatchConfidence.NO_MATCH
                || detectionResult.getMatchedCompany() == null) {
            return null;
        }

        String invNum = "DUP-INV-" + String.format("%06d", System.currentTimeMillis() % 1000000);

        CompanyDuplicateInvestigation investigation = CompanyDuplicateInvestigation.builder()
                .investigationNumber(invNum)
                .verificationCase(vCase)
                .candidateCompany(candidateCompany)
                .matchedCompany(detectionResult.getMatchedCompany())
                .matchedCase(detectionResult.getMatchedCase())
                .confidence(detectionResult.getConfidence())
                .status(DuplicateInvestigationStatus.DETECTED)
                .matchScore(detectionResult.getMatchScore() != null ? detectionResult.getMatchScore() : 0.0)
                .matchedIdentifiers(detectionResult.getMatchedField())
                .matchReasons(String.join("; ", detectionResult.getMatchReasons()))
                .build();

        investigation = investigationRepository.save(investigation);

        if (vCase != null) {
            auditEventRepository.save(VerificationAuditEvent.builder()
                    .verificationCase(vCase)
                    .actorEmail("system@hyrrapp.com")
                    .actorType("SYSTEM")
                    .action("POTENTIAL_DUPLICATE_DETECTED")
                    .stage("DUPLICATE_DETECTION")
                    .details("Potential duplicate detected (" + detectionResult.getConfidence()
                            + ") matching company: " + detectionResult.getMatchedCompany().getName()
                            + " (Investigation: " + invNum + ")")
                    .correlationId("DUP-" + UUID.randomUUID().toString().substring(0, 8))
                    .build());
        }

        return investigation;
    }

    @Transactional(readOnly = true)
    public Page<DuplicateInvestigationSummaryDto> getInvestigations(
            DuplicateInvestigationStatus status,
            DuplicateMatchConfidence confidence,
            Pageable pageable) {

        return investigationRepository.searchInvestigations(status, confidence, pageable)
                .map(this::mapToSummary);
    }

    @Transactional(readOnly = true)
    public DuplicateInvestigationDetailDto getInvestigationDetails(Long id, String reviewerEmail) {
        validateReviewerAccess(reviewerEmail);

        CompanyDuplicateInvestigation inv = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate investigation not found: " + id));

        Company candidate = inv.getCandidateCompany();
        Company matched = inv.getMatchedCompany();
        CompanyVerificationCase matchedCase = inv.getMatchedCase();
        CompanyVerificationCase candidateCase = inv.getVerificationCase();

        List<DuplicateResolutionAction> permittedActions = calculatePermittedActions(inv.getStatus());

        List<DuplicateInvestigationDetailDto.InvestigationHistoryEventDto> history = new ArrayList<>();
        if (candidateCase != null) {
            List<VerificationAuditEvent> events = auditEventRepository
                    .findByVerificationCaseIdOrderByCreatedAtDesc(candidateCase.getId());
            for (VerificationAuditEvent e : events) {
                if (e.getAction() != null && e.getAction().contains("DUPLICATE")) {
                    history.add(DuplicateInvestigationDetailDto.InvestigationHistoryEventDto.builder()
                            .action(e.getAction())
                            .actorEmail(e.getActorEmail())
                            .details(e.getDetails())
                            .stage(e.getStage())
                            .timestamp(e.getCreatedAt())
                            .build());
                }
            }
        }

        List<String> reasons = inv.getMatchReasons() != null && !inv.getMatchReasons().isBlank()
                ? Arrays.asList(inv.getMatchReasons().split(";\\s*"))
                : List.of();

        return DuplicateInvestigationDetailDto.builder()
                .id(inv.getId())
                .investigationNumber(inv.getInvestigationNumber())
                .confidence(inv.getConfidence())
                .status(inv.getStatus())
                .matchScore(inv.getMatchScore())
                .matchedIdentifiers(inv.getMatchedIdentifiers())
                .matchReasons(reasons)
                // Candidate
                .candidateCompanyId(candidate.getId())
                .candidateCompanyName(candidate.getName())
                .candidateLegalName(candidate.getLegalRegisteredName())
                .candidateDomain(candidate.getDomain())
                .candidateWebsite(candidate.getWebsite())
                .candidateRegistrationNo(candidate.getBusinessRegistrationNo())
                .candidateTaxId(candidate.getTaxIdEin())
                .candidateCountry(candidate.getCountry())
                .candidateCity(candidate.getCity())
                .candidateAddress(candidate.getAddress())
                .candidateVerificationStatus(candidate.getVerificationStatus())
                .candidateCaseId(candidateCase != null ? candidateCase.getId() : null)
                .candidateCaseNumber(candidateCase != null ? candidateCase.getCaseNumber() : null)
                .candidateOwnerEmail(candidateCase != null && candidateCase.getOwnerUser() != null
                        ? candidateCase.getOwnerUser().getEmail() : candidate.getEmail())
                // Matched
                .matchedCompanyId(matched.getId())
                .matchedCompanyName(matched.getName())
                .matchedLegalName(matched.getLegalRegisteredName())
                .matchedDomain(matched.getDomain())
                .matchedWebsite(matched.getWebsite())
                .matchedRegistrationNo(matched.getBusinessRegistrationNo())
                .matchedTaxId(matched.getTaxIdEin())
                .matchedCountry(matched.getCountry())
                .matchedCity(matched.getCity())
                .matchedAddress(matched.getAddress())
                .matchedCompanyStatus(matched.getStatus())
                .matchedVerificationStatus(matched.getVerificationStatus())
                .matchedCaseId(matchedCase != null ? matchedCase.getId() : null)
                .matchedCaseNumber(matchedCase != null ? matchedCase.getCaseNumber() : null)
                .matchedCaseStatus(matchedCase != null ? matchedCase.getStatus().name() : null)
                // Review metadata
                .assignedReviewerId(inv.getAssignedReviewer() != null ? inv.getAssignedReviewer().getId() : null)
                .assignedReviewerEmail(inv.getAssignedReviewer() != null ? inv.getAssignedReviewer().getEmail() : null)
                .resolutionAction(inv.getResolutionAction())
                .resolutionNotes(inv.getResolutionNotes())
                .resolvedById(inv.getResolvedBy() != null ? inv.getResolvedBy().getId() : null)
                .resolvedByEmail(inv.getResolvedBy() != null ? inv.getResolvedBy().getEmail() : null)
                .resolvedAt(inv.getResolvedAt())
                .createdAt(inv.getCreatedAt())
                .updatedAt(inv.getUpdatedAt())
                .version(inv.getVersion())
                .permittedActions(permittedActions)
                .history(history)
                .build();
    }

    @Transactional
    public DuplicateResolutionResponse resolveInvestigation(
            Long id,
            DuplicateResolutionRequest request,
            String reviewerEmail) {

        User reviewer = validateReviewerAccess(reviewerEmail);

        CompanyDuplicateInvestigation inv = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate investigation not found: " + id));

        DuplicateInvestigationStatus previousStatus = inv.getStatus();
        List<DuplicateResolutionAction> permitted = calculatePermittedActions(previousStatus);

        if (!permitted.contains(request.getAction())) {
            throw new DuplicateInvestigationTransitionException(
                    "Action " + request.getAction() + " is not permitted from status " + previousStatus);
        }

        DuplicateInvestigationStatus newStatus = determineTargetStatus(request.getAction());

        inv.setStatus(newStatus);
        inv.setResolutionAction(request.getAction());
        inv.setResolutionNotes(request.getNotes());
        inv.setResolvedBy(reviewer);
        inv.setResolvedAt(LocalDateTime.now());

        if (request.getAction() == DuplicateResolutionAction.LINK_TO_EXISTING_CASE && request.getTargetCaseId() != null) {
            caseRepository.findById(request.getTargetCaseId()).ifPresent(inv::setMatchedCase);
        }

        inv = investigationRepository.save(inv);

        // Record Audit Event
        if (inv.getVerificationCase() != null) {
            auditEventRepository.save(VerificationAuditEvent.builder()
                    .verificationCase(inv.getVerificationCase())
                    .actorEmail(reviewer.getEmail())
                    .actorId(reviewer.getId())
                    .actorType(reviewer.getRole() != null ? reviewer.getRole().name() : "ADMIN")
                    .action("DUPLICATE_INVESTIGATION_RESOLVED")
                    .stage("DUPLICATE_RESOLUTION")
                    .previousStatus(previousStatus.name())
                    .newStatus(newStatus.name())
                    .reason(request.getNotes())
                    .details("Investigation " + inv.getInvestigationNumber() + " resolved with action: "
                            + request.getAction() + ". Notes: " + request.getNotes())
                    .correlationId("RESOLVE-" + UUID.randomUUID().toString().substring(0, 8))
                    .build());
        }

        log.info("Duplicate investigation '{}' resolved by '{}' with action '{}' -> status '{}'",
                inv.getInvestigationNumber(), reviewer.getEmail(), request.getAction(), newStatus);

        return DuplicateResolutionResponse.builder()
                .success(true)
                .message("Investigation resolution recorded successfully")
                .investigationId(inv.getId())
                .investigationNumber(inv.getInvestigationNumber())
                .previousStatus(previousStatus)
                .newStatus(newStatus)
                .actionTaken(request.getAction())
                .resolutionNotes(request.getNotes())
                .resolvedByEmail(reviewer.getEmail())
                .resolvedAt(inv.getResolvedAt())
                .build();
    }

    @Transactional
    public DuplicateInvestigationDetailDto assignReviewer(Long id, String targetReviewerEmail, String actorEmail) {
        validateReviewerAccess(actorEmail);

        CompanyDuplicateInvestigation inv = investigationRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Duplicate investigation not found: " + id));

        User targetReviewer = userRepository.findByEmail(targetReviewerEmail.trim().toLowerCase())
                .orElseThrow(() -> new ResourceNotFoundException("Target reviewer not found: " + targetReviewerEmail));

        inv.setAssignedReviewer(targetReviewer);
        if (inv.getStatus() == DuplicateInvestigationStatus.DETECTED) {
            inv.setStatus(DuplicateInvestigationStatus.UNDER_REVIEW);
        }

        inv = investigationRepository.save(inv);

        if (inv.getVerificationCase() != null) {
            auditEventRepository.save(VerificationAuditEvent.builder()
                    .verificationCase(inv.getVerificationCase())
                    .actorEmail(actorEmail)
                    .action("DUPLICATE_INVESTIGATION_ASSIGNED")
                    .stage("DUPLICATE_RESOLUTION")
                    .details("Assigned investigation " + inv.getInvestigationNumber() + " to " + targetReviewer.getEmail())
                    .correlationId("ASSIGN-" + UUID.randomUUID().toString().substring(0, 8))
                    .build());
        }

        return getInvestigationDetails(id, actorEmail);
    }

    private User validateReviewerAccess(String userEmail) {
        if (userEmail == null) {
            throw new UnauthorizedException("Authentication required");
        }
        User user = userRepository.findByEmail(userEmail.trim().toLowerCase())
                .orElseThrow(() -> new UnauthorizedException("User not found: " + userEmail));

        if (user.getRole() != Role.ADMIN && user.getRole() != Role.SUPER_ADMIN) {
            throw new UnauthorizedException("Reviewer or Super Admin role required to access duplicate investigations");
        }
        return user;
    }

    private List<DuplicateResolutionAction> calculatePermittedActions(DuplicateInvestigationStatus status) {
        if (status == DuplicateInvestigationStatus.DETECTED) {
            return List.of(
                    DuplicateResolutionAction.MARK_CONFIRMED_DUPLICATE,
                    DuplicateResolutionAction.MARK_FALSE_POSITIVE,
                    DuplicateResolutionAction.LINK_TO_EXISTING_CASE,
                    DuplicateResolutionAction.REQUEST_EVIDENCE,
                    DuplicateResolutionAction.ESCALATE_FOR_INVESTIGATION,
                    DuplicateResolutionAction.ALLOW_REVERIFICATION,
                    DuplicateResolutionAction.DISMISS
            );
        } else if (status == DuplicateInvestigationStatus.UNDER_REVIEW) {
            return List.of(
                    DuplicateResolutionAction.MARK_CONFIRMED_DUPLICATE,
                    DuplicateResolutionAction.MARK_FALSE_POSITIVE,
                    DuplicateResolutionAction.LINK_TO_EXISTING_CASE,
                    DuplicateResolutionAction.ALLOW_REVERIFICATION,
                    DuplicateResolutionAction.DISMISS
            );
        }
        return List.of(); // Terminal states
    }

    private DuplicateInvestigationStatus determineTargetStatus(DuplicateResolutionAction action) {
        return switch (action) {
            case MARK_CONFIRMED_DUPLICATE -> DuplicateInvestigationStatus.CONFIRMED_DUPLICATE;
            case MARK_FALSE_POSITIVE -> DuplicateInvestigationStatus.NOT_A_DUPLICATE;
            case LINK_TO_EXISTING_CASE -> DuplicateInvestigationStatus.LINKED_TO_EXISTING_CASE;
            case ALLOW_REVERIFICATION -> DuplicateInvestigationStatus.RESOLVED;
            case REQUEST_EVIDENCE, ESCALATE_FOR_INVESTIGATION -> DuplicateInvestigationStatus.UNDER_REVIEW;
            case DISMISS -> DuplicateInvestigationStatus.DISMISSED;
        };
    }

    private DuplicateInvestigationSummaryDto mapToSummary(CompanyDuplicateInvestigation inv) {
        return DuplicateInvestigationSummaryDto.builder()
                .id(inv.getId())
                .investigationNumber(inv.getInvestigationNumber())
                .candidateCompanyId(inv.getCandidateCompany().getId())
                .candidateCompanyName(inv.getCandidateCompany().getName())
                .matchedCompanyId(inv.getMatchedCompany().getId())
                .matchedCompanyName(inv.getMatchedCompany().getName())
                .verificationCaseId(inv.getVerificationCase() != null ? inv.getVerificationCase().getId() : null)
                .caseNumber(inv.getVerificationCase() != null ? inv.getVerificationCase().getCaseNumber() : null)
                .confidence(inv.getConfidence())
                .status(inv.getStatus())
                .matchScore(inv.getMatchScore())
                .matchedIdentifiers(inv.getMatchedIdentifiers())
                .assignedReviewerEmail(inv.getAssignedReviewer() != null ? inv.getAssignedReviewer().getEmail() : null)
                .createdAt(inv.getCreatedAt())
                .resolvedAt(inv.getResolvedAt())
                .build();
    }
}
