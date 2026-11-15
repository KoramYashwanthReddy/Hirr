package com.hyrrapp.modules.jobs.postlaunch.service.impl;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.observability.logging.SensitiveDataRedactor;
import com.hyrrapp.modules.jobs.postlaunch.dto.CandidateFeedbackDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.CandidateFeedbackRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.ReviewFeedbackRequest;
import com.hyrrapp.modules.jobs.postlaunch.entity.CandidateExperienceFeedbackEntity;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
import com.hyrrapp.modules.jobs.postlaunch.repository.CandidateExperienceFeedbackRepository;
import com.hyrrapp.modules.jobs.postlaunch.service.CandidateExperienceFeedbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class CandidateExperienceFeedbackServiceImpl implements CandidateExperienceFeedbackService {

    private final CandidateExperienceFeedbackRepository feedbackRepository;

    @Override
    @Transactional
    public CandidateFeedbackDto submitFeedback(Long userId, CandidateFeedbackRequest request) {
        String sanitizedText = request.getFeedbackText() != null
                ? SensitiveDataRedactor.redact(request.getFeedbackText().trim())
                : null;

        CandidateExperienceFeedbackEntity entity = CandidateExperienceFeedbackEntity.builder()
                .userId(userId)
                .category(request.getCategory())
                .rating(request.getRating())
                .workflowStage(request.getWorkflowStage().trim())
                .jobId(request.getJobId())
                .feedbackText(sanitizedText)
                .issueRef(request.getIssueRef() != null ? request.getIssueRef().trim() : null)
                .reviewStatus(FeedbackReviewStatus.NEW)
                .build();

        CandidateExperienceFeedbackEntity saved = feedbackRepository.save(entity);
        log.info("[FEEDBACK] Candidate feedback submitted for category {} on stage {}", saved.getCategory(), saved.getWorkflowStage());
        return mapToDto(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CandidateFeedbackDto> getMyFeedback(Long userId) {
        if (userId == null) return List.of();
        return feedbackRepository.findByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(this::mapToDto)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public Page<CandidateFeedbackDto> getAllFeedback(FeedbackCategory category, FeedbackReviewStatus status, Pageable pageable) {
        Page<CandidateExperienceFeedbackEntity> page;
        if (category != null) {
            page = feedbackRepository.findByCategory(category, pageable);
        } else if (status != null) {
            page = feedbackRepository.findByReviewStatus(status, pageable);
        } else {
            page = feedbackRepository.findAll(pageable);
        }
        return page.map(this::mapToDto);
    }

    @Override
    @Transactional
    public CandidateFeedbackDto reviewFeedback(Long id, ReviewFeedbackRequest request, String reviewerEmail) {
        CandidateExperienceFeedbackEntity entity = feedbackRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate feedback not found with id: " + id));

        entity.setReviewStatus(request.getReviewStatus());
        entity.setReviewNotes(request.getReviewNotes() != null ? request.getReviewNotes().trim() : null);
        entity.setReviewedBy(reviewerEmail != null ? reviewerEmail : "admin@hyrrapp.com");
        entity.setReviewedAt(LocalDateTime.now());

        CandidateExperienceFeedbackEntity updated = feedbackRepository.save(entity);
        log.info("[FEEDBACK] Reviewed feedback #{} new status: {}", id, updated.getReviewStatus());
        return mapToDto(updated);
    }

    private CandidateFeedbackDto mapToDto(CandidateExperienceFeedbackEntity e) {
        return CandidateFeedbackDto.builder()
                .id(e.getId())
                .userId(e.getUserId())
                .category(e.getCategory())
                .rating(e.getRating())
                .workflowStage(e.getWorkflowStage())
                .jobId(e.getJobId())
                .feedbackText(e.getFeedbackText())
                .issueRef(e.getIssueRef())
                .reviewStatus(e.getReviewStatus())
                .reviewNotes(e.getReviewNotes())
                .reviewedBy(e.getReviewedBy())
                .reviewedAt(e.getReviewedAt())
                .createdAt(e.getCreatedAt())
                .build();
    }
}

