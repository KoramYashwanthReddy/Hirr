package com.hyrrapp.modules.support.sla.service;

import com.hyrrapp.modules.support.sla.dto.*;

import java.util.List;
import java.util.Optional;

public interface SlaPolicyService {

    List<SlaPolicyDto> listPolicies(SlaPolicyStatus status, SlaPolicyScope scope, String tenantId, int page, int size);

    Optional<SlaPolicyDto> getPolicyById(String policyId);

    SlaPolicyDto createPolicy(CreateSlaPolicyRequest request, String actor);

    SlaPolicyDto updatePolicy(String policyId, UpdateSlaPolicyRequest request, String actor);

    SlaPolicyValidationResultDto validatePolicy(String policyId);

    SlaPolicyDto activatePolicy(String policyId, String actor);

    SlaPolicyDto deactivatePolicy(String policyId, String actor);

    List<SlaPolicyVersionDto> getPolicyVersions(String policyId);

    SlaPolicyResolutionResultDto resolvePolicy(SlaPolicyResolutionRequest request);

    Optional<TicketSlaAssignmentDto> getTicketSlaAssignment(String ticketReference);

    TicketSlaAssignmentDto assignSlaToTicket(String ticketReference, SlaPolicyResolutionRequest context);
}

