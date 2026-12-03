package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.impl.OAuthStateServiceImpl;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuthStateBindingTest {

    private final OAuthStateServiceImpl stateService = new OAuthStateServiceImpl();

    @Test
    void rejectsUnboundStateCreationEvenWhenRedisIsDisabled() {
        assertThatThrownBy(() -> stateService.generateState(OAuthProvider.GOOGLE, "pkce-verifier"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("browser binding is required");
    }

    @Test
    void wrongBrowserBindingDoesNotConsumeTransactionAndCorrectBindingWorksOnce() {
        String state = stateService.generateState(OAuthProvider.GOOGLE, "pkce-verifier", "browser-secret");

        assertThatThrownBy(() -> stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "other-browser"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("browser binding is invalid");

        assertThat(stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "browser-secret"))
                .isEqualTo("pkce-verifier");
        assertThatThrownBy(() -> stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "browser-secret"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already consumed");
    }
}
