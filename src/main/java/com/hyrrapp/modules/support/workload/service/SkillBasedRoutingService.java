package com.hyrrapp.modules.support.workload.service;

import com.hyrrapp.modules.support.workload.dto.*;

import java.util.List;
import java.util.Optional;

public interface SkillBasedRoutingService {

    List<RoutingPolicyDto> listPolicies(String departmentId, String queueId, Boolean activeOnly, String companyScope);

    Optional<RoutingPolicyDto> getPolicyById(String policyId);

    RoutingPolicyDto createPolicy(CreateRoutingPolicyRequest request, String actor);

    Optional<RoutingPolicyDto> updatePolicy(String policyId, UpdateRoutingPolicyRequest request, String actor);

    Optional<RoutingPolicyDto> updatePolicyStatus(String policyId, boolean active, String actor);

    RoutingPreviewResultDto previewRouting(RoutingPreviewRequest request, String companyScope);

    ExecuteRoutingResultDto executeRouting(String ticketReference, String actor, String companyScope);

    List<RoutingDecisionRecordDto> getRoutingDecisions(String ticketReference, String outcome, int page, int size);

    List<SkillCoverageReportDto> getSkillCoverage(String companyScope);
}

