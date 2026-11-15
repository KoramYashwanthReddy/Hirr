package com.hyrrapp.modules.support.incident.review.service.impl;

import com.hyrrapp.modules.support.incident.entity.MajorIncidentEntity;
import com.hyrrapp.modules.support.incident.repository.MajorIncidentRepository;
import com.hyrrapp.modules.support.incident.review.dto.*;
import com.hyrrapp.modules.support.incident.review.entity.PostIncidentReviewEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewAuditLogEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewParticipantEntity;
import com.hyrrapp.modules.support.incident.review.entity.ReviewReportVersionEntity;
import com.hyrrapp.modules.support.incident.review.repository.*;
import com.hyrrapp.modules.support.incident.review.service.PostIncidentReviewService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.Year;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class PostIncidentReviewServiceImpl implements PostIncidentReviewService {

    private final PostIncidentReviewRepository reviewRepository;
    private final ReviewParticipantRepository participantRepository;
    private final ReviewFindingRepository findingRepository;
    private final CorrectivePreventiveActionRepository actionRepository;
    private final ReviewReportVersionRepository reportVersionRepository;
    private final ReviewAuditLogRepository auditLogRepository;

    @Autowired(required = false)
    private MajorIncidentRepository majorIncidentRepository;

    @Override
    @Transactional
    public PostIncidentReviewResponse createReview(CreatePostIncidentReviewRequest request, String actorUserId) {
        log.info("Creating Post-Incident Review for incident: {} by actor: {}", request.getIncidentReference(), actorUserId);

        // Optional incident validation
        String severitySnapshot = "SEV2";
        if (majorIncidentRepository != null && request.getIncidentId() != null) {
            Optional<MajorIncidentEntity> incidentOpt = majorIncidentRepository.findById(request.getIncidentId());
            if (incidentOpt.isPresent()) {
                MajorIncidentEntity incident = incidentOpt.get();
                if (incident.getSeverity() != null) {
                    severitySnapshot = incident.getSeverity();
                }
            }
        }

        int year = Year.now().getValue();
        long nextVal = reviewRepository.count() + 1;
        String reference = String.format("PIR-%d-%04d", year, nextVal);

        // Ensure unique reference
        int suffix = 1;
        while (reviewRepository.findByReviewReference(reference).isPresent()) {
            reference = String.format("PIR-%d-%04d", year, nextVal + suffix);
            suffix++;
        }

        String leadUserId = request.getReviewLeadUserId() != null ? request.getReviewLeadUserId() : actorUserId;
        String leadName = request.getReviewLeadName() != null ? request.getReviewLeadName() : "Review Lead";

        PostIncidentReviewEntity review = PostIncidentReviewEntity.builder()
                .reviewReference(reference)
                .incidentId(request.getIncidentId())
                .incidentReference(request.getIncidentReference())
                .severitySnapshot(severitySnapshot)
                .title(request.getTitle())
                .summary(request.getSummary())
                .scopeDescription(request.getScopeDescription())
                .status("INITIATED")
                .reviewLeadUserId(leadUserId)
                .reviewLeadName(leadName)
                .reviewLeadEmail(request.getReviewLeadEmail())
                .targetCompletionDate(request.getTargetCompletionDate() != null ? request.getTargetCompletionDate() : LocalDateTime.now().plusDays(14))
                .createdByUserId(actorUserId)
                .build();

        PostIncidentReviewEntity saved = reviewRepository.save(review);

        // Auto-add review lead as participant
        ReviewParticipantEntity leadParticipant = ReviewParticipantEntity.builder()
                .reviewId(saved.getId())
                .reviewReference(saved.getReviewReference())
                .userId(leadUserId)
                .userName(leadName)
                .userEmail(request.getReviewLeadEmail())
                .participantRole("FACILITATOR")
                .department("Incident Management")
                .isAttendedMeeting(false)
                .assignedResponsibilities("Primary Review Lead and facilitator")
                .build();
        participantRepository.save(leadParticipant);

        recordAudit(saved.getId(), "REVIEW_CREATED", "PostIncidentReview", saved.getId(),
                "Review created with reference " + reference, null, "INITIATED", actorUserId);

        return toReviewResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PostIncidentReviewResponse getReviewById(Long id) {
        PostIncidentReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + id));
        return toReviewResponse(review);
    }

    @Override
    @Transactional(readOnly = true)
    public PostIncidentReviewResponse getReviewByReference(String reference) {
        PostIncidentReviewEntity review = reviewRepository.findByReviewReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with reference: " + reference));
        return toReviewResponse(review);
    }

    @Override
    @Transactional(readOnly = true)
    public PostIncidentReviewResponse getReviewByIncidentId(Long incidentId) {
        PostIncidentReviewEntity review = reviewRepository.findByIncidentId(incidentId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found for incident id: " + incidentId));
        return toReviewResponse(review);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<PostIncidentReviewResponse> listReviews(String status, Long incidentId, String search, Pageable pageable) {
        List<PostIncidentReviewEntity> all = reviewRepository.findAll();

        List<PostIncidentReviewEntity> filtered = all.stream()
                .filter(r -> status == null || status.isBlank() || r.getStatus().equalsIgnoreCase(status))
                .filter(r -> incidentId == null || incidentId.equals(r.getIncidentId()))
                .filter(r -> search == null || search.isBlank() ||
                        (r.getTitle() != null && r.getTitle().toLowerCase().contains(search.toLowerCase())) ||
                        (r.getReviewReference() != null && r.getReviewReference().toLowerCase().contains(search.toLowerCase())) ||
                        (r.getIncidentReference() != null && r.getIncidentReference().toLowerCase().contains(search.toLowerCase())) ||
                        (r.getReviewLeadName() != null && r.getReviewLeadName().toLowerCase().contains(search.toLowerCase())))
                .sorted(Comparator.comparing(PostIncidentReviewEntity::getCreatedAt, Comparator.nullsLast(Comparator.reverseOrder())))
                .collect(Collectors.toList());

        int start = (int) pageable.getOffset();
        int end = Math.min((start + pageable.getPageSize()), filtered.size());
        List<PostIncidentReviewResponse> pagedResponses = (start <= end)
                ? filtered.subList(start, end).stream().map(this::toReviewResponse).collect(Collectors.toList())
                : Collections.emptyList();

        return new PageImpl<>(pagedResponses, pageable, filtered.size());
    }

    @Override
    @Transactional
    public PostIncidentReviewResponse updateReview(Long id, UpdatePostIncidentReviewRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + id));

        String prevStatus = review.getStatus();
        if (request.getTitle() != null) review.setTitle(request.getTitle());
        if (request.getSummary() != null) review.setSummary(request.getSummary());
        if (request.getScopeDescription() != null) review.setScopeDescription(request.getScopeDescription());
        if (request.getStatus() != null && !request.getStatus().isBlank()) review.setStatus(request.getStatus().toUpperCase());
        if (request.getTargetCompletionDate() != null) review.setTargetCompletionDate(request.getTargetCompletionDate());
        if (request.getMeetingScheduledAt() != null) review.setMeetingScheduledAt(request.getMeetingScheduledAt());
        if (request.getMeetingConductedAt() != null) review.setMeetingConductedAt(request.getMeetingConductedAt());
        if (request.getMeetingNotes() != null) review.setMeetingNotes(request.getMeetingNotes());
        if (request.getExecutiveSummary() != null) review.setExecutiveSummary(request.getExecutiveSummary());

        PostIncidentReviewEntity saved = reviewRepository.save(review);
        recordAudit(saved.getId(), "REVIEW_UPDATED", "PostIncidentReview", saved.getId(),
                "Review details updated", prevStatus, saved.getStatus(), actorUserId);

        return toReviewResponse(saved);
    }

    @Override
    @Transactional
    public PostIncidentReviewResponse assignReviewLead(Long id, AssignReviewLeadRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + id));

        String oldLead = review.getReviewLeadUserId();
        review.setReviewLeadUserId(request.getReviewLeadUserId());
        review.setReviewLeadName(request.getReviewLeadName());
        review.setReviewLeadEmail(request.getReviewLeadEmail());

        PostIncidentReviewEntity saved = reviewRepository.save(review);

        // Also add or update participant
        Optional<ReviewParticipantEntity> existingLead = participantRepository.findByReviewIdAndUserId(id, request.getReviewLeadUserId());
        if (existingLead.isEmpty()) {
            ReviewParticipantEntity participant = ReviewParticipantEntity.builder()
                    .reviewId(id)
                    .reviewReference(saved.getReviewReference())
                    .userId(request.getReviewLeadUserId())
                    .userName(request.getReviewLeadName())
                    .userEmail(request.getReviewLeadEmail())
                    .participantRole("FACILITATOR")
                    .department("Incident Management")
                    .isAttendedMeeting(false)
                    .assignedResponsibilities(request.getAssignmentReason() != null ? request.getAssignmentReason() : "Assigned Review Lead")
                    .build();
            participantRepository.save(participant);
        }

        recordAudit(saved.getId(), "LEAD_ASSIGNED", "PostIncidentReview", saved.getId(),
                "Lead assigned to " + request.getReviewLeadName() + " (" + request.getReviewLeadUserId() + ")",
                oldLead, request.getReviewLeadUserId(), actorUserId);

        return toReviewResponse(saved);
    }

    @Override
    @Transactional
    public PostIncidentReviewResponse updateReviewStatus(Long id, String newStatus, String reason, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + id));

        String prevStatus = review.getStatus();
        review.setStatus(newStatus.toUpperCase());
        PostIncidentReviewEntity saved = reviewRepository.save(review);

        recordAudit(saved.getId(), "STATUS_CHANGED", "PostIncidentReview", saved.getId(),
                "Status changed to " + newStatus + (reason != null ? ". Reason: " + reason : ""),
                prevStatus, newStatus.toUpperCase(), actorUserId);

        return toReviewResponse(saved);
    }

    @Override
    @Transactional
    public PostIncidentReviewResponse closeReview(Long id, ClosePostIncidentReviewRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + id));

        ReviewClosureEligibilityResponse eligibility = evaluateClosureEligibility(id);

        boolean forceOverride = Boolean.TRUE.equals(request.getForceOverrideWithOpenActions());

        if (!eligibility.getEligible() && !forceOverride) {
            String reasons = String.join("; ", eligibility.getBlockingReasons());
            throw new IllegalStateException("Post-Incident Review cannot be closed: " + reasons);
        }

        if (forceOverride) {
            if (request.getOverrideAuthorizationReason() == null || request.getOverrideAuthorizationReason().trim().isEmpty()) {
                throw new IllegalArgumentException("Override authorization reason is mandatory when closing review with open actions or unapproved report.");
            }
            log.warn("Post-Incident Review {} closed via override by user {}. Reason: {}",
                    review.getReviewReference(), actorUserId, request.getOverrideAuthorizationReason());
        }

        String prevStatus = review.getStatus();
        review.setStatus("COMPLETED");
        review.setClosedAt(LocalDateTime.now());
        review.setClosedByUserId(actorUserId);
        review.setClosedByName(actorUserId != null ? actorUserId : "Manager");
        review.setClosureReason(request.getClosureSummary() != null ? request.getClosureSummary() : "Review formally closed.");

        PostIncidentReviewEntity saved = reviewRepository.save(review);

        recordAudit(saved.getId(), "REVIEW_CLOSED", "PostIncidentReview", saved.getId(),
                forceOverride ? "Review closed with authorized override: " + request.getOverrideAuthorizationReason()
                              : "Review closed successfully: " + saved.getClosureSummary(),
                prevStatus, "COMPLETED", actorUserId);

        return toReviewResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public ReviewClosureEligibilityResponse evaluateClosureEligibility(Long id) {
        PostIncidentReviewEntity review = reviewRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + id));

        List<String> blockingReasons = new ArrayList<>();

        // Check report approval
        Optional<ReviewReportVersionEntity> latestReportOpt = reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(id);
        boolean reportApproved = latestReportOpt.isPresent() && "APPROVED".equalsIgnoreCase(latestReportOpt.get().getStatus());
        if (!reportApproved) {
            blockingReasons.add("Final Post-Incident Review Report is not approved (current status: " +
                    (latestReportOpt.map(ReviewReportVersionEntity::getStatus).orElse("NO_REPORT")) + ")");
        }

        // Check mandatory actions
        long totalActions = actionRepository.countByReviewId(id);
        long mandatoryActions = actionRepository.countByReviewIdAndIsMandatoryForReviewClosureTrue(id);
        long unverifiedMandatory = actionRepository.countUnverifiedMandatoryActionsForReview(id);

        if (unverifiedMandatory > 0) {
            blockingReasons.add(unverifiedMandatory + " mandatory corrective/preventive actions have not been independently verified effective");
        }

        boolean eligible = blockingReasons.isEmpty();

        return ReviewClosureEligibilityResponse.builder()
                .reviewId(review.getId())
                .reviewReference(review.getReviewReference())
                .eligible(eligible)
                .reportApproved(reportApproved)
                .totalActionCount(totalActions)
                .mandatoryActionCount(mandatoryActions)
                .unverifiedMandatoryActionCount(unverifiedMandatory)
                .blockingReasons(blockingReasons)
                .canOverrideWithManagerPermission(true)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public PostIncidentReviewWorkspaceMetricsResponse getWorkspaceMetrics() {
        long totalReviews = reviewRepository.count();
        long activeReviews = reviewRepository.countActiveReviews();
        long reviewsPendingApproval = reviewRepository.countByStatus("PENDING_APPROVAL");
        long completedReviews = reviewRepository.countByStatus("COMPLETED");

        long totalFindings = findingRepository.count();
        long totalRootCauses = findingRepository.countByFindingType("ROOT_CAUSE");

        long totalActions = actionRepository.count();
        long openActions = actionRepository.countOpenActions();
        long overdueActions = actionRepository.countOverdueActions(LocalDateTime.now());
        long verifiedEffective = actionRepository.countByStatus("VERIFIED_EFFECTIVE");

        double effectivenessRate = (totalActions > 0) ? ((double) verifiedEffective / totalActions) * 100.0 : 0.0;

        List<Object[]> statusCounts = reviewRepository.countReviewsByStatusGrouped();
        Map<String, Long> reviewsByStatus = new HashMap<>();
        for (Object[] row : statusCounts) {
            if (row[0] != null) reviewsByStatus.put(row[0].toString(), (Long) row[1]);
        }

        List<Object[]> actionStatusCounts = actionRepository.countActionsByStatusGrouped();
        Map<String, Long> actionsByStatus = new HashMap<>();
        for (Object[] row : actionStatusCounts) {
            if (row[0] != null) actionsByStatus.put(row[0].toString(), (Long) row[1]);
        }

        List<Object[]> actionTypeCounts = actionRepository.countActionsByTypeGrouped();
        Map<String, Long> actionsByType = new HashMap<>();
        for (Object[] row : actionTypeCounts) {
            if (row[0] != null) actionsByType.put(row[0].toString(), (Long) row[1]);
        }

        List<Object[]> findingCatCounts = findingRepository.countFindingsByCategoryGrouped();
        Map<String, Long> findingsByCategory = new HashMap<>();
        for (Object[] row : findingCatCounts) {
            if (row[0] != null) findingsByCategory.put(row[0].toString(), (Long) row[1]);
        }

        return PostIncidentReviewWorkspaceMetricsResponse.builder()
                .totalReviews(totalReviews)
                .activeReviews(activeReviews)
                .reviewsPendingApproval(reviewsPendingApproval)
                .completedReviews(completedReviews)
                .totalFindings(totalFindings)
                .totalRootCauses(totalRootCauses)
                .totalActions(totalActions)
                .openActions(openActions)
                .overdueActions(overdueActions)
                .verifiedEffectiveActions(verifiedEffective)
                .actionEffectivenessRatePercent(Math.round(effectivenessRate * 100.0) / 100.0)
                .reviewsByStatus(reviewsByStatus)
                .actionsByStatus(actionsByStatus)
                .actionsByType(actionsByType)
                .findingsByCategory(findingsByCategory)
                .build();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewParticipantResponse> listParticipants(Long reviewId) {
        return participantRepository.findByReviewIdOrderByCreatedAtAsc(reviewId)
                .stream()
                .map(this::toParticipantResponse)
                .collect(Collectors.toList());
    }

    @Override
    @Transactional
    public ReviewParticipantResponse addParticipant(Long reviewId, AddReviewParticipantRequest request, String actorUserId) {
        PostIncidentReviewEntity review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new IllegalArgumentException("Post-Incident Review not found with id: " + reviewId));

        ReviewParticipantEntity participant = ReviewParticipantEntity.builder()
                .reviewId(review.getId())
                .reviewReference(review.getReviewReference())
                .userId(request.getUserId())
                .userName(request.getParticipantName())
                .userEmail(request.getParticipantEmail())
                .participantRole(request.getRoleName())
                .department(request.getDepartment())
                .isAttendedMeeting(false)
                .assignedResponsibilities(request.getContributionNotes())
                .build();

        ReviewParticipantEntity saved = participantRepository.save(participant);

        recordAudit(review.getId(), "PARTICIPANT_ADDED", "ReviewParticipant", saved.getId(),
                "Added participant " + request.getParticipantName() + " (" + request.getRoleName() + ")",
                null, request.getUserId(), actorUserId);

        return toParticipantResponse(saved);
    }

    @Override
    @Transactional
    public void removeParticipant(Long reviewId, Long participantId, String actorUserId) {
        ReviewParticipantEntity participant = participantRepository.findById(participantId)
                .orElseThrow(() -> new IllegalArgumentException("Participant not found with id: " + participantId));

        if (!participant.getReviewId().equals(reviewId)) {
            throw new IllegalArgumentException("Participant does not belong to review: " + reviewId);
        }

        participantRepository.delete(participant);
        recordAudit(reviewId, "PARTICIPANT_REMOVED", "ReviewParticipant", participantId,
                "Removed participant " + participant.getParticipantName(), participant.getUserId(), null, actorUserId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ReviewAuditLogResponse> getReviewAuditLogs(Long reviewId) {
        return auditLogRepository.findByReviewIdOrderByCreatedAtDesc(reviewId)
                .stream()
                .map(this::toAuditLogResponse)
                .collect(Collectors.toList());
    }

    private void recordAudit(Long reviewId, String action, String entityType, Long entityId,
                             String details, String previousState, String newState, String actorUserId) {
        ReviewAuditLogEntity audit = ReviewAuditLogEntity.builder()
                .reviewId(reviewId)
                .reviewReference("PIR-" + reviewId)
                .actionType(action)
                .entityType(entityType)
                .entityId(entityId)
                .description(details)
                .previousState(previousState)
                .newState(newState)
                .actorUserId(actorUserId != null ? actorUserId : "SYSTEM")
                .actorName(actorUserId != null ? actorUserId : "SYSTEM")
                .createdAt(LocalDateTime.now())
                .build();
        auditLogRepository.save(audit);
    }

    private PostIncidentReviewResponse toReviewResponse(PostIncidentReviewEntity entity) {
        Long findingCount = findingRepository.countByReviewId(entity.getId());
        Long actionCount = actionRepository.countByReviewId(entity.getId());
        Long openActionCount = actionRepository.countOpenActionsForReview(entity.getId());
        Long participantCount = (long) participantRepository.findByReviewIdOrderByCreatedAtAsc(entity.getId()).size();

        Optional<ReviewReportVersionEntity> latestReport = reportVersionRepository.findTopByReviewIdOrderByVersionNumberDesc(entity.getId());
        String latestReportStatus = latestReport.map(ReviewReportVersionEntity::getStatus).orElse("NONE");
        Integer latestReportVersion = latestReport.map(ReviewReportVersionEntity::getVersionNumber).orElse(null);

        return PostIncidentReviewResponse.builder()
                .id(entity.getId())
                .reviewReference(entity.getReviewReference())
                .incidentId(entity.getIncidentId())
                .incidentReference(entity.getIncidentReference())
                .severitySnapshot(entity.getSeveritySnapshot())
                .title(entity.getTitle())
                .summary(entity.getSummary())
                .scopeDescription(entity.getScopeDescription())
                .status(entity.getStatus())
                .reviewLeadUserId(entity.getReviewLeadUserId())
                .reviewLeadName(entity.getReviewLeadName())
                .reviewLeadEmail(entity.getReviewLeadEmail())
                .targetCompletionDate(entity.getTargetCompletionDate())
                .meetingScheduledAt(entity.getMeetingScheduledAt())
                .meetingConductedAt(entity.getMeetingConductedAt())
                .meetingNotes(entity.getMeetingNotes())
                .executiveSummary(entity.getExecutiveSummary())
                .closedAt(entity.getClosedAt())
                .closedByUserId(entity.getClosedByUserId())
                .closureSummary(entity.getClosureSummary())
                .findingCount(findingCount)
                .actionCount(actionCount)
                .openActionCount(openActionCount)
                .participantCount(participantCount)
                .latestReportStatus(latestReportStatus)
                .latestReportVersion(latestReportVersion)
                .createdByUserId(entity.getCreatedByUserId())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReviewParticipantResponse toParticipantResponse(ReviewParticipantEntity entity) {
        return ReviewParticipantResponse.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .userId(entity.getUserId())
                .participantName(entity.getParticipantName())
                .participantEmail(entity.getParticipantEmail())
                .roleName(entity.getRoleName())
                .department(entity.getDepartment())
                .attendedReviewMeeting(entity.getAttendedReviewMeeting())
                .contributionNotes(entity.getContributionNotes())
                .createdAt(entity.getCreatedAt())
                .updatedAt(entity.getUpdatedAt())
                .build();
    }

    private ReviewAuditLogResponse toAuditLogResponse(ReviewAuditLogEntity entity) {
        return ReviewAuditLogResponse.builder()
                .id(entity.getId())
                .reviewId(entity.getReviewId())
                .action(entity.getAction())
                .entityType(entity.getEntityType())
                .entityId(entity.getEntityId())
                .details(entity.getDetails())
                .previousState(entity.getPreviousState())
                .newState(entity.getNewState())
                .performedByUserId(entity.getPerformedByUserId())
                .timestamp(entity.getTimestamp())
                .build();
    }
}
