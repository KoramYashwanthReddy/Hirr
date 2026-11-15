package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.*;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;

public interface CustomerSuccessRelationshipService {
    CompanyRelationshipDto createRelationship(CreateCompanyRelationshipRequest request, UserPrincipal principal);
    CompanyRelationshipDto getRelationship(String relationshipId);
    CompanyRelationshipDto getRelationshipByCompanyId(Long companyId);
    CompanyRelationshipDto updateRelationship(String relationshipId, UpdateCompanyRelationshipRequest request, UserPrincipal principal);
    CompanyRelationshipDto assignOwner(String relationshipId, AssignRelationshipOwnerRequest request, UserPrincipal principal);
    List<RelationshipOwnershipHistoryDto> getOwnershipHistory(String relationshipId);
    Page<CompanyRelationshipDto> searchRelationships(String query, String status, String segment, String health, String priority, Long ownerId, Pageable pageable);
}

