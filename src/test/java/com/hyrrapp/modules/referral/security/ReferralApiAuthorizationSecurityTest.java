package com.hyrrapp.modules.referral.security;

import com.hyrrapp.modules.referral.controller.ReferralRiskAssessmentController;
import com.hyrrapp.modules.referral.credits.controller.HirrCreditHistoryAndStatementController;
import com.hyrrapp.modules.referral.credits.controller.HirrCreditWalletController;
import com.hyrrapp.modules.referral.currency.controller.CurrencyPrecisionController;
import com.hyrrapp.modules.referral.model.ReferralPermission;
import com.hyrrapp.modules.referral.service.ReferralAuthorizationService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@DisplayName("Module 91: Referral API Authorization & Controller Security Tests")
class ReferralApiAuthorizationSecurityTest {

    @Test
    @DisplayName("HirrCreditHistoryAndStatementController enforces authenticated access at class level")
    void testHirrCreditHistoryController_HasPreAuthorize() {
        PreAuthorize annotation = HirrCreditHistoryAndStatementController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).contains("isAuthenticated()");
    }

    @Test
    @DisplayName("CurrencyPrecisionController enforces authenticated access at class level")
    void testCurrencyPrecisionController_HasPreAuthorize() {
        PreAuthorize annotation = CurrencyPrecisionController.class.getAnnotation(PreAuthorize.class);
        assertThat(annotation).isNotNull();
        assertThat(annotation.value()).contains("isAuthenticated()");
    }

    @Test
    @DisplayName("ReferralRiskAssessmentController endpoints strictly enforce role authorization")
    void testReferralRiskAssessmentController_MethodsHavePreAuthorize() throws Exception {
        Method assessMethod = ReferralRiskAssessmentController.class.getDeclaredMethod(
                "assessReferralRisk", Authentication.class, Long.class, Long.class,
                com.hyrrapp.modules.referral.dto.AssessReferralRiskRequest.class
        );
        PreAuthorize assessAuth = assessMethod.getAnnotation(PreAuthorize.class);
        assertThat(assessAuth).isNotNull();
        assertThat(assessAuth.value()).contains("RECRUITER");

        Method getRulesMethod = ReferralRiskAssessmentController.class.getDeclaredMethod(
                "getRiskRules", Authentication.class, com.hyrrapp.modules.referral.model.RiskRuleCategory.class, Boolean.class
        );
        PreAuthorize rulesAuth = getRulesMethod.getAnnotation(PreAuthorize.class);
        assertThat(rulesAuth).isNotNull();
        assertThat(rulesAuth.value()).contains("SUPER_ADMIN");
        assertThat(rulesAuth.value()).doesNotContain("RECRUITER");
    }

    @Test
    @DisplayName("HirrCreditWalletController endpoints enforce role and identity checks")
    void testHirrCreditWalletController_HasPreAuthorize() throws Exception {
        Method meMethod = HirrCreditWalletController.class.getDeclaredMethod("getMyIndividualWallet", Authentication.class);
        PreAuthorize meAuth = meMethod.getAnnotation(PreAuthorize.class);
        assertThat(meAuth).isNotNull();
        assertThat(meAuth.value()).contains("isAuthenticated()");

        Method platformMethod = HirrCreditWalletController.class.getDeclaredMethod("listPlatformWallets", Authentication.class);
        PreAuthorize platformAuth = platformMethod.getAnnotation(PreAuthorize.class);
        assertThat(platformAuth).isNotNull();
        assertThat(platformAuth.value()).contains("SUPER_ADMIN");
    }

    @Test
    @DisplayName("ReferralSecurityEvaluator correctly evaluates permissions and catches errors securely")
    void testReferralSecurityEvaluator() {
        ReferralAuthorizationService authService = mock(ReferralAuthorizationService.class);
        ReferralSecurityEvaluator evaluator = new ReferralSecurityEvaluator(authService);
        Authentication authentication = mock(Authentication.class);

        when(authService.hasPermission(eq(authentication), eq(ReferralPermission.REFERRAL_ADMINISTRATION_READ)))
                .thenReturn(true);
        when(authService.hasCompanyPermission(eq(authentication), eq(ReferralPermission.REFERRAL_POLICY_MANAGE), eq(10L)))
                .thenReturn(true);

        assertThat(evaluator.hasPermission(authentication, "REFERRAL_ADMINISTRATION_READ")).isTrue();
        assertThat(evaluator.hasCompanyPermission(authentication, "REFERRAL_POLICY_MANAGE", 10L)).isTrue();
        assertThat(evaluator.isPlatformAdmin(authentication)).isTrue();

        // Invalid permission string safely returns false instead of throwing uncaught exception
        assertThat(evaluator.hasPermission(authentication, "NON_EXISTENT_PERMISSION")).isFalse();
    }
}

