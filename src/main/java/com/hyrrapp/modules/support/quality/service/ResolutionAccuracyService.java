package com.hyrrapp.modules.support.quality.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.quality.dto.QualityReviewDto;
import com.hyrrapp.modules.support.quality.dto.RecordResolutionAccuracyRequest;

public interface ResolutionAccuracyService {

    QualityReviewDto recordAccuracy(String reviewId, RecordResolutionAccuracyRequest request, UserPrincipal principal);

    QualityReviewDto getAccuracyAssessment(String reviewId);
}

