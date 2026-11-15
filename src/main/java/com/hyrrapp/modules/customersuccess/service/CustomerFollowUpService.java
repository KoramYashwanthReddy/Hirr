package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateFollowUpActivityRequest;
import com.hyrrapp.modules.customersuccess.dto.CustomerFollowUpActivityDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateFollowUpActivityRequest;

import java.util.List;

public interface CustomerFollowUpService {
    CustomerFollowUpActivityDto createFollowUp(String relationshipId, CreateFollowUpActivityRequest request, UserPrincipal principal);
    CustomerFollowUpActivityDto getFollowUp(String activityId);
    CustomerFollowUpActivityDto updateFollowUp(String activityId, UpdateFollowUpActivityRequest request, UserPrincipal principal);
    List<CustomerFollowUpActivityDto> getFollowUpsForRelationship(String relationshipId);
    List<CustomerFollowUpActivityDto> getFollowUpsForCompany(Long companyId);
    List<CustomerFollowUpActivityDto> getOverdueFollowUps();
}

