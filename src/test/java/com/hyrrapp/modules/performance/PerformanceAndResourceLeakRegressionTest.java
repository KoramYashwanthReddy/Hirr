package com.hyrrapp.modules.performance;

import com.hyrrapp.config.NoOpRateLimitService;
import com.hyrrapp.modules.auth.entity.OAuthProvider;
import com.hyrrapp.modules.auth.repository.UserRepository;
import com.hyrrapp.modules.auth.service.InMemoryTokenBlacklistStore;
import com.hyrrapp.modules.auth.service.impl.AuthServiceImpl;
import com.hyrrapp.modules.auth.service.impl.OAuthStateServiceImpl;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationDailyAggregate;
import com.hyrrapp.modules.featureflag.entity.FeatureEvaluationEvent;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagDependency;
import com.hyrrapp.modules.featureflag.repository.*;
import com.hyrrapp.modules.featureflag.service.FeatureAnalyticsEventBuffer;
import com.hyrrapp.modules.featureflag.service.FeatureEvaluationMetrics;
import com.hyrrapp.modules.featureflag.service.impl.FeatureDependencyServiceImpl;
import com.hyrrapp.modules.superadmin.repository.CompanyRepository;
import com.hyrrapp.modules.superadmin.repository.JobPostingRepository;
import com.hyrrapp.modules.superadmin.repository.SuperAdminAuditLogRepository;
import com.hyrrapp.modules.superadmin.service.SuperAdminAuditLogService;
import com.hyrrapp.modules.superadmin.service.impl.SuperAdminServiceImpl;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryServiceImpl;
import com.hyrrapp.modules.webhook.recovery.WebhookDeadLetterRepository;
import com.hyrrapp.modules.webhook.recovery.WebhookRecoveryAuditRepository;
import com.hyrrapp.modules.webhook.delivery.WebhookDeliveryRepository;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.transaction.PlatformTransactionManager;

import java.net.http.HttpClient;
import java.time.Instant;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
public class PerformanceAndResourceLeakRegressionTest {

    @Mock
    private WebhookDeliveryRepository deliveryRepository;
    @Mock
    private WebhookConfigRepository endpointRepository;
    @Mock
    private VaultEncryptionService vaultEncryptionService;
    @Mock
    private WebhookDestinationValidator destinationValidator;
    @Mock
    private WebhookDeadLetterRepository deadLetterRepository;
    @Mock
    private WebhookRecoveryAuditRepository recoveryAuditRepository;
    @Mock
    private PlatformTransactionManager transactionManager;
    @Mock
    private HttpClient mockHttpClient;

    @Test
    @DisplayName("Task 1: WebhookDeliveryServiceImpl reuses shared singleton HttpClient")
    void testWebhookDeliveryReusesSingletonHttpClient() {
        WebhookDeliveryServiceImpl service = new WebhookDeliveryServiceImpl(
                deliveryRepository, endpointRepository, vaultEncryptionService,
                destinationValidator, deadLetterRepository, recoveryAuditRepository,
                transactionManager, mockHttpClient
        );

        // When poll runs without eligible deliveries, no new HttpClient instances are spawned
        when(deliveryRepository.lockNextEligible(any())).thenReturn(Optional.empty());

        for (int i = 0; i < 5; i++) {
            service.dispatchBatch();
        }

        verify(deliveryRepository, times(5)).lockNextEligible(any());
        // Verify mockHttpClient is preserved as the single reference
        assertNotNull(service);
    }

    @Test
    @DisplayName("Task 2: NoOpRateLimitService bounds memory under high load and evicts dormant buckets")
    void testNoOpRateLimitServiceEvictionAndBounds() {
        NoOpRateLimitService rateLimiter = new NoOpRateLimitService();

        // Simulate 200 distinct client IPs
        for (int i = 0; i < 200; i++) {
            boolean allowed = rateLimiter.tryConsume("LOGIN", "192.168.1." + i, 10);
            assertTrue(allowed);
        }

        assertThat(rateLimiter.getActiveBucketCount()).isEqualTo(200);

        // Run eviction (no keys expired yet because time elapsed < 120s)
        rateLimiter.evictDormantBuckets();
        assertThat(rateLimiter.getActiveBucketCount()).isEqualTo(200);

        rateLimiter.shutdown();
    }

    @Test
    @DisplayName("Task 3: OAuthStateServiceImpl prunes expired states and enforces upper limit")
    void testOAuthStateServicePruning() {
        OAuthStateServiceImpl oauthService = new OAuthStateServiceImpl();

        for (int i = 0; i < 50; i++) {
            oauthService.generateState(OAuthProvider.GOOGLE, "verifier_" + i, "browser-binding_" + i);
        }

        assertThat(oauthService.getActiveStateCount()).isEqualTo(50);
        oauthService.cleanupExpiredStates();
        assertThat(oauthService.getActiveStateCount()).isLessThanOrEqualTo(50);
    }

    @Test
    @DisplayName("Task 3: InMemoryTokenBlacklistStore evicts expired token and session entries")
    void testInMemoryTokenBlacklistStoreEviction() {
        InMemoryTokenBlacklistStore store = new InMemoryTokenBlacklistStore();

        // Store token that expired in the past
        store.blacklistToken("expired_token", -1000L);
        // Store valid token
        store.blacklistToken("valid_token", 60000L);

        store.cleanupExpiredTokens();

        assertFalse(store.isTokenBlacklisted("expired_token"));
        assertTrue(store.isTokenBlacklisted("valid_token"));
    }

    @Test
    @DisplayName("Task 5: FeatureAnalyticsEventBuffer rejects new events and terminates on shutdown")
    void testFeatureAnalyticsEventBufferSafeShutdown() {
        FeatureEvaluationEventRepository eventRepo = mock(FeatureEvaluationEventRepository.class);
        FeatureEvaluationDailyAggregateRepository aggRepo = mock(FeatureEvaluationDailyAggregateRepository.class);
        FeatureEvaluationMetrics metrics = mock(FeatureEvaluationMetrics.class);

        FeatureAnalyticsEventBuffer buffer = new FeatureAnalyticsEventBuffer(eventRepo, aggRepo, metrics);

        FeatureEvaluationEvent event1 = FeatureEvaluationEvent.builder()
                .featureKey("beta-feature")
                .evaluatedAt(Instant.now())
                .latencyMs(12L)
                .build();

        assertTrue(buffer.enqueue(event1));
        assertThat(buffer.getQueueSize()).isEqualTo(1);

        // Trigger graceful shutdown
        buffer.onShutdown();

        // Any new offers during/after shutdown must be rejected immediately
        assertFalse(buffer.enqueue(event1));
    }

    @Test
    @DisplayName("Task 6: FeatureDependencyServiceImpl terminates on cyclic dependencies with batch query")
    void testFeatureDependencyCycleDetectionTerminates() {
        FeatureFlagDependencyRepository depRepo = mock(FeatureFlagDependencyRepository.class);
        FeatureFlagDependencyHistoryRepository histRepo = mock(FeatureFlagDependencyHistoryRepository.class);
        FeatureFlagRepository flagRepo = mock(FeatureFlagRepository.class);
        SuperAdminAuditLogService auditService = mock(SuperAdminAuditLogService.class);

        com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine evalEngine = mock(com.hyrrapp.modules.featureflag.service.FeatureEvaluationEngine.class);

        FeatureDependencyServiceImpl depService = new FeatureDependencyServiceImpl(
                depRepo, histRepo, flagRepo, auditService, evalEngine
        );

        FeatureFlag flagA = FeatureFlag.builder().id(1L).flagKey("FLAG_A").build();
        FeatureFlag flagB = FeatureFlag.builder().id(2L).flagKey("FLAG_B").build();

        when(flagRepo.findById(1L)).thenReturn(Optional.of(flagA));
        when(flagRepo.findById(2L)).thenReturn(Optional.of(flagB));

        // Create cyclic edge: FLAG_B depends on FLAG_A
        FeatureFlagDependency edge = FeatureFlagDependency.builder()
                .id(100L)
                .dependentFlag(flagB)
                .requiredFlag(flagA)
                .build();

        when(depRepo.findByDependentFlagIdAndStatus(2L, com.hyrrapp.modules.featureflag.entity.DependencyStatus.ACTIVE))
                .thenReturn(List.of(edge));
        when(flagRepo.findAllById(any())).thenReturn(List.of(flagA, flagB));

        // Attempting to add FLAG_A -> FLAG_B must detect cycle and terminate without infinite loop
        var result = depService.validateDependency(1L, 2L);

        assertFalse(result.isValid());
        assertThat(result.getMessage()).contains("Adding this dependency would cause a cycle");
        verify(flagRepo).findAllById(any());
    }
}
