package com.hyrrapp.common.policy.enforcement.adapter;

import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.EnforcementMode;

import java.util.List;
import java.util.Set;

/**
 * Contract implemented by each bounded-context domain authorization adapter.
 */
public interface DomainAuthorizationAdapter {

    String adapterId();

    String domainId();

    String owningModule();

    String owningService();

    String adapterVersion();

    Set<String> supportedResourceTypes();

    Set<String> supportedActions();

    Set<String> supportedPermissions();

    Set<String> requiredContextProviders();

    Set<String> supportedObligations();

    Set<EnforcementMode> supportedModes();

    record EnforcementPointBlueprint(
            String id,
            String layer,
            String location,
            String resourceType,
            String actionName,
            String canonicalPermission,
            List<String> requiredObligations,
            boolean enforcedVerified,
            boolean missingEnforcement,
            String verificationEvidence
    ) { }

    List<EnforcementPointBlueprint> enforcementPoints();
}
