package com.hyrrapp.modules.customersuccess.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.customersuccess.dto.CreateRelationshipRiskRequest;
import com.hyrrapp.modules.customersuccess.dto.RelationshipRiskDto;
import com.hyrrapp.modules.customersuccess.dto.UpdateRelationshipRiskRequest;

import java.util.List;

public interface RelationshipRiskService {
    RelationshipRiskDto createRisk(String relationshipId, CreateRelationshipRiskRequest request, UserPrincipal principal);
    RelationshipRiskDto getRisk(String riskId);
    RelationshipRiskDto updateRisk(String riskId, UpdateRelationshipRiskRequest request, UserPrincipal principal);
    List<RelationshipRiskDto> getRisksForRelationship(String relationshipId);
    List<RelationshipRiskDto> getRisksForCompany(Long companyId);
}

