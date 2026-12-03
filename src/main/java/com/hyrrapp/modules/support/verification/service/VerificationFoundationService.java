package com.hyrrapp.modules.support.verification.service;

import com.hyrrapp.modules.support.verification.dto.VerificationFoundationDtos;

import java.util.List;

public interface VerificationFoundationService {
    VerificationFoundationDtos.Summary assess();
    VerificationFoundationDtos.Run executeAssessment(String actor, VerificationFoundationDtos.AssessmentRequest request);
    List<VerificationFoundationDtos.Run> history();
}
