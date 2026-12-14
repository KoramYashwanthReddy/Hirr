package com.hyrrapp.modules.auth.service;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.service.impl.OAuthStateServiceImpl;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import static org.mockito.Mockito.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class OAuthStateBindingTest {

    private final Map<String, String> redisValues = new ConcurrentHashMap<>();
    private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
    @SuppressWarnings("unchecked")
    private final ValueOperations<String, String> values = mock(ValueOperations.class);
    private final OAuthStateServiceImpl stateService = new OAuthStateServiceImpl(redis);

    OAuthStateBindingTest() {
        when(redis.opsForValue()).thenReturn(values);
        when(values.setIfAbsent(anyString(), anyString(), any(java.time.Duration.class))).thenAnswer(call ->
                redisValues.putIfAbsent(call.getArgument(0), call.getArgument(1)) == null);
        when(values.getAndDelete(anyString())).thenAnswer(call -> redisValues.remove(call.getArgument(0)));
    }

    @Test
    void rejectsUnboundStateCreation() {
        assertThatThrownBy(() -> stateService.generateState(OAuthProvider.GOOGLE, "pkce-verifier"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("browser binding is required");
    }

    @Test
    void wrongBrowserBindingConsumesTransactionAndCannotBeReplayed() {
        String state = stateService.generateState(OAuthProvider.GOOGLE, "pkce-verifier", "browser-secret");

        assertThatThrownBy(() -> stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "other-browser"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("browser binding is invalid");

        assertThatThrownBy(() -> stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "browser-secret"))
                .isInstanceOf(BusinessException.class)
                .hasMessageContaining("already consumed");
    }

    @Test
    void correctBindingWorksExactlyOnce() {
        String state = stateService.generateState(OAuthProvider.GOOGLE, "pkce-verifier", "browser-secret");
        assertThat(stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "browser-secret"))
                .isEqualTo("pkce-verifier");
        assertThatThrownBy(() -> stateService.validateAndConsumeState(state, OAuthProvider.GOOGLE, "browser-secret"))
                .hasMessageContaining("already consumed");
    }
}
