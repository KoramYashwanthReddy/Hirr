package com.hyrrapp.modules.jobs.postlaunch.service;

import com.hyrrapp.modules.jobs.postlaunch.dto.CandidateFeedbackDto;
import com.hyrrapp.modules.jobs.postlaunch.dto.CandidateFeedbackRequest;
import com.hyrrapp.modules.jobs.postlaunch.dto.ReviewFeedbackRequest;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackCategory;
import com.hyrrapp.modules.jobs.postlaunch.enums.FeedbackReviewStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CandidateExperienceFeedbackService {

    CandidateFeedbackDto submitFeedback(Long userId, CandidateFeedbackRequest request);

    List<CandidateFeedbackDto> getMyFeedback(Long userId);

    Page<CandidateFeedbackDto> getAllFeedback(FeedbackCategory category, FeedbackReviewStatus status, Pageable pageable);

    CandidateFeedbackDto reviewFeedback(Long id, ReviewFeedbackRequest request, String reviewerEmail);
}

