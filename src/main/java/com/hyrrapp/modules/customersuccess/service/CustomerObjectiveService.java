package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateCustomerObjectiveRequest;
import com.hyrrapp.modules.customersuccess.dto.CustomerObjectiveDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateCustomerObjectiveRequest;

import java.util.List;

public interface CustomerObjectiveService {
    CustomerObjectiveDto createObjective(String relationshipId, CreateCustomerObjectiveRequest request, UserPrincipal principal);
    CustomerObjectiveDto getObjective(String objectiveId);
    CustomerObjectiveDto updateObjective(String objectiveId, UpdateCustomerObjectiveRequest request, UserPrincipal principal);
    List<CustomerObjectiveDto> getObjectivesForRelationship(String relationshipId);
    List<CustomerObjectiveDto> getObjectivesForCompany(Long companyId);
}

