package com.hyrrapp.modules.support.improvement.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.improvement.dto.FollowUpAssessmentDto;
import com.hyrrapp.modules.support.improvement.dto.RecordAssessmentRequest;
import com.hyrrapp.modules.support.improvement.dto.VerifyAssessmentRequest;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface FollowUpAssessmentService {

    FollowUpAssessmentDto recordAssessment(String planId, RecordAssessmentRequest request, UserPrincipal principal);

    FollowUpAssessmentDto verifyAssessment(String assessmentId, VerifyAssessmentRequest request, UserPrincipal principal);

    List<FollowUpAssessmentDto> getAssessmentsByPlan(String planId);

    Page<FollowUpAssessmentDto> searchAssessments(String planId, String verificationStatus, Pageable pageable);
}
