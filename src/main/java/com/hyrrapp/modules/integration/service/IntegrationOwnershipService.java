package com.hyrrapp.modules.integration.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.integration.dto.IntegrationOwnershipDto;
import com.hyrrapp.modules.integration.dto.TransferOwnershipRequest;
import com.hyrrapp.modules.integration.entity.IntegrationInstance;
import com.hyrrapp.modules.integration.model.IntegrationCapability;

public interface IntegrationOwnershipService {

    /**
     * Validate structural ownership invariants across scopes.
     * Throws OwnershipInvariantException if violated.
     */
    void validateInvariants(IntegrationInstance instance);

    /**
     * Verify whether the authenticated user has access and permission to perform
     * the requested capability on the target integration instance.
     */
    void verifyAccess(UserPrincipal principal, IntegrationInstance instance, IntegrationCapability requiredCapability);

    /**
     * Transfer integration instance ownership to a new valid tenant, user, or platform scope.
     */
    IntegrationOwnershipDto transferOwnership(UserPrincipal principal, Long instanceId, TransferOwnershipRequest request);

    /**
     * Retrieve detailed ownership metadata, tenant relationships, and permissions for an instance.
     */
    IntegrationOwnershipDto getOwnershipMetadata(UserPrincipal principal, Long instanceId);

    /**
     * Diagnostic verification of ownership invariants and tenant isolation status.
     */
    IntegrationOwnershipDto verifyOwnershipIntegrity(UserPrincipal principal, Long instanceId);
}
