package com.hyrrapp.modules.referral.compensation;

import com.hyrrapp.modules.referral.compensation.controller.ReferralRewardCompensationController;
import com.hyrrapp.modules.referral.compensation.service.ReferralRewardCompensationService;
import com.hyrrapp.modules.referral.credits.controller.HirrCreditRedemptionRecoveryAndReconciliationController;
import com.hyrrapp.modules.referral.credits.service.HirrCreditRedemptionRecoveryAndReconciliationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

@SpringJUnitConfig(ReferralCompensationAuthorizationTest.MethodSecurityConfiguration.class)
class ReferralCompensationAuthorizationTest {

    @Configuration
    @EnableMethodSecurity
    static class MethodSecurityConfiguration {
        @Bean
        ReferralRewardCompensationService compensationService() {
            return mock(ReferralRewardCompensationService.class);
        }

        @Bean
        ReferralRewardCompensationController compensationController(ReferralRewardCompensationService service) {
            return new ReferralRewardCompensationController(service);
        }

        @Bean
        HirrCreditRedemptionRecoveryAndReconciliationService creditRecoveryService() {
            return mock(HirrCreditRedemptionRecoveryAndReconciliationService.class);
        }

        @Bean
        HirrCreditRedemptionRecoveryAndReconciliationController creditRecoveryController(
                HirrCreditRedemptionRecoveryAndReconciliationService service) {
            return new HirrCreditRedemptionRecoveryAndReconciliationController(service);
        }
    }

    @Autowired
    private ReferralRewardCompensationController controller;

    @Autowired
    private ReferralRewardCompensationService service;

    @Autowired
    private HirrCreditRedemptionRecoveryAndReconciliationController creditController;

    @Autowired
    private HirrCreditRedemptionRecoveryAndReconciliationService creditService;

    @AfterEach
    void clearSecurityContext() {
        SecurityContextHolder.clearContext();
        org.mockito.Mockito.reset(service);
        org.mockito.Mockito.reset(creditService);
    }

    private void authenticate(String role) {
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                "user", "n/a", List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }

    @Test
    void batchRejectsCompanyAdministratorBeforeServiceInvocation() {
        authenticate("COMPANY_ADMIN");
        assertThrows(AccessDeniedException.class, () -> controller.processBatchTerminations(50, null));
        verifyNoInteractions(service);
    }

    @Test
    void batchAllowsCanonicalPlatformAdministratorRole() {
        authenticate("SYSTEM_ADMIN");
        assertNotNull(controller.processBatchTerminations(50, SecurityContextHolder.getContext().getAuthentication()));
        verify(service).processBatchVerifiedEarlyTerminations(eq(50), any());
    }

    @Test
    void financialMutationRejectsRecruiterBeforeServiceInvocation() {
        authenticate("RECRUITER");
        assertThrows(AccessDeniedException.class, () -> controller.processCompensation(100L, null, null));
        verifyNoInteractions(service);
    }

    @Test
    void creditRecoveryBatchRejectsOrdinaryUser() {
        authenticate("USER");
        assertThrows(AccessDeniedException.class, () -> creditController.processDueRecoveryBatch(50, null));
        verifyNoInteractions(creditService);
    }

    @Test
    void creditRecoveryBatchAcceptsCanonicalSystemAdministrator() {
        authenticate("SYSTEM_ADMIN");
        assertNotNull(creditController.processDueRecoveryBatch(50, SecurityContextHolder.getContext().getAuthentication()));
        verify(creditService).processDueRecoveryCasesBatch(eq(50), any());
    }
}
