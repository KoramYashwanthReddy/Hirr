package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateHealthAssessmentRequest;
import com.hyrrapp.modules.customersuccess.dto.RelationshipHealthAssessmentDto;

import java.util.List;

public interface RelationshipHealthService {
    RelationshipHealthAssessmentDto createAssessment(String relationshipId, CreateHealthAssessmentRequest request, UserPrincipal principal);
    RelationshipHealthAssessmentDto getLatestAssessment(String relationshipId);
    List<RelationshipHealthAssessmentDto> getAssessmentHistory(String relationshipId);
}

