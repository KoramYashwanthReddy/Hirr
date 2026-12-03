package com.hyrrapp.common.policy.simulation;

import com.hyrrapp.common.policy.PolicyEvaluationEngine;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.modules.auth.entity.Role;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.util.Set;

/**
 * Spring-managed wrapper around Module 39 PolicySimulationService enforcing
 * fail-closed non-authoritative simulation and tenant/caller visibility bounds.
 */
@Service
public class PolicySimulationSpringService {

    private static final Set<Role> DIAGNOSTIC_ADMIN_ROLES = Set.of(
            Role.SUPER_ADMIN, Role.SYSTEM_ADMIN, Role.SECURITY_ADMIN, Role.ADMIN, Role.AUDIT_ADMIN
    );

    private final PolicySimulationService delegate;

    public PolicySimulationSpringService(TenantAuthorizationService tenantAuthorizationService,
                                         UserRepository userRepository) {
        this.delegate = new PolicySimulationService(
                new PolicyEvaluationEngine(),
                (callerId, targetPrincipalId, tenantId) -> canInspect(callerId, targetPrincipalId, tenantId,
                        tenantAuthorizationService, userRepository),
                Clock.systemUTC());
    }

    public PolicySimulationModels.Result simulate(PolicySimulationModels.Request request) {
        return delegate.simulate(request);
    }

    private static boolean canInspect(String callerId,
                                      String targetPrincipalId,
                                      Long tenantId,
                                      TenantAuthorizationService tenantAuthorizationService,
                                      UserRepository userRepository) {
        if (callerId == null || callerId.isBlank() || tenantId == null) {
            return false;
        }
        long callerNumId;
        try {
            callerNumId = Long.parseLong(callerId);
        } catch (NumberFormatException ex) {
            return false;
        }
        return userRepository.findById(callerNumId)
                .filter(user -> user.isEnabled() && !user.isDeleted())
                .map(user -> {
                    if (user.getRole() != null && DIAGNOSTIC_ADMIN_ROLES.contains(user.getRole())) {
                        return true;
                    }
                    UserPrincipal principal = UserPrincipal.builder()
                            .id(user.getId())
                            .email(user.getEmail())
                            .role(user.getRole())
                            .enabled(user.isEnabled())
                            .build();
                    try {
                        tenantAuthorizationService.validateTenantAccess(tenantId, principal);
                        return callerId.equals(targetPrincipalId)
                                || tenantAuthorizationService.isUserAuthorizedForTenant(callerNumId, tenantId);
                    } catch (RuntimeException ex) {
                        return false;
                    }
                })
                .orElse(false);
    }
}
