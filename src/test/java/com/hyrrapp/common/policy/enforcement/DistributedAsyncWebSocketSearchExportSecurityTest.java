package com.hyrrapp.common.policy.enforcement;

import com.hyrrapp.common.communication.DelegatedUserContext;
import com.hyrrapp.common.communication.InternalServiceAuthenticationToken;
import com.hyrrapp.common.communication.InternalTenantContext;
import com.hyrrapp.common.policy.enforcement.adapter.DomainAdapterRegistryService;
import com.hyrrapp.common.policy.enforcement.async.WorkerAuthorizationEnforcer;
import com.hyrrapp.common.policy.enforcement.async.WorkerAuthorizationEnforcer.AsyncExecutionContext;
import com.hyrrapp.common.policy.enforcement.cache.EnforcementCacheService;
import com.hyrrapp.common.policy.enforcement.context.TrustedContextResolutionService;
import com.hyrrapp.common.policy.enforcement.controller.InternalEnforcementController;
import com.hyrrapp.common.policy.enforcement.distribution.PolicyDistributionService;
import com.hyrrapp.common.policy.enforcement.integration.SearchAndExportAuthorizationEnforcer;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels;
import com.hyrrapp.common.policy.enforcement.model.CanonicalEnforcementModels.*;
import com.hyrrapp.common.policy.enforcement.pdp.CanonicalPolicyDecisionPoint;
import com.hyrrapp.common.policy.enforcement.pep.CanonicalPolicyEnforcementPoint;
import com.hyrrapp.common.policy.enforcement.revision.SecurityRevisionService;
import com.hyrrapp.common.processing.entity.ProcessingConsumerInboxEntity;
import com.hyrrapp.common.processing.repository.ProcessingConsumerInboxRepository;
import com.hyrrapp.common.tenant.TenantAuthorizationService;
import com.hyrrapp.config.redis.CacheService;
import com.hyrrapp.modules.auth.security.CustomUserDetailsService;
import com.hyrrapp.modules.auth.security.JwtTokenProvider;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.auth.service.TokenBlacklistService;
import com.hyrrapp.modules.support.chat.service.SupportChatService;
import com.hyrrapp.modules.websocket.security.WebSocketAuthInterceptor;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.messaging.Message;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.AuthenticationException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class DistributedAsyncWebSocketSearchExportSecurityTest {

    @Mock private CanonicalPolicyDecisionPoint pdp;
    @Mock private CanonicalPolicyEnforcementPoint pep;
    @Mock private PolicyDistributionService distributionService;
    @Mock private DomainAdapterRegistryService adapterRegistry;
    @Mock private TrustedContextResolutionService contextResolver;
    @Mock private SecurityRevisionService revisionService;
    @Mock private ProcessingConsumerInboxRepository inboxRepo;
    @Mock private CacheService cacheBackend;
    @Mock private JwtTokenProvider jwtTokenProvider;
    @Mock private CustomUserDetailsService userDetailsService;
    @Mock private SupportChatService supportChatService;
    @Mock private ObjectProvider<TokenBlacklistService> blacklistProvider;
    @Mock private ObjectProvider<TenantAuthorizationService> tenantAuthProvider;

    @AfterEach
    void cleanup() {
        InternalTenantContext.clear();
    }

    @Test
    void internalControllerBlocksConfusedDeputyMismatch() {
        InternalEnforcementController controller = new InternalEnforcementController(pdp, pep, distributionService, adapterRegistry);
        DelegatedUserContext delegated = DelegatedUserContext.builder().userId(7L).tenantId("10").build();
        InternalServiceAuthenticationToken token = new InternalServiceAuthenticationToken(
                "hyrrapp-billing-service", "10", delegated);
        EnforcementRequest mismatchedReq = new EnforcementRequest(
                "req-1", "corr-1", 99L, 99L, "hyrrapp-billing-service", null, null,
                10L, 10L, null, "billing", "ep:billing:read", "billing_invoice", "inv-1",
                1L, "read", "billing.invoice.read", Map.of(), null, null,
                ExecutionMode.AUTHORITATIVE, CanonicalEnforcementModels.CONTRACT_VERSION, "OPERATIONAL", false, false, true);

        assertThrows(PolicyEnforcementException.class, () -> controller.evaluateRemote(mismatchedReq, token));
        verifyNoInteractions(pep);
    }

    @Test
    void workerEnforcerBlocksUnverifiedWorkerAndDuplicateOrStaleEvents() {
        WorkerAuthorizationEnforcer enforcer = new WorkerAuthorizationEnforcer(contextResolver, pep, revisionService, inboxRepo);
        AsyncExecutionContext untrustedWorker = new AsyncExecutionContext(
                "rogue-worker", false, 7L, 10L, "jobs", "job_posting", "1", "publish", "jobs.posting.publish", 1L, "c1");
        assertThrows(PolicyEnforcementException.class, () -> enforcer.authorizeWorkerExecution(untrustedWorker, true));

        when(inboxRepo.findByConsumerIdAndEventIdAndHandlerName("worker-1", "evt-dup", "IAM_SECURITY_EVENT"))
                .thenReturn(Optional.of(ProcessingConsumerInboxEntity.builder().consumerId("worker-1").eventId("evt-dup").build()));
        assertFalse(enforcer.acceptIdempotentSecurityEvent("worker-1", "evt-dup", "IAM_SECURITY_EVENT", RevisionType.ASSIGNMENT, 10L, 7L, 2L));

        when(inboxRepo.findByConsumerIdAndEventIdAndHandlerName("worker-1", "evt-stale", "IAM_SECURITY_EVENT"))
                .thenReturn(Optional.empty());
        when(revisionService.acceptMonotonicUpdate(RevisionType.ASSIGNMENT, 10L, 7L, 1L, "worker-1"))
                .thenThrow(PolicyEnforcementException.conflict(com.hyrrapp.common.exception.ErrorCode.POLICY_REVISION_STALE, "stale"));
        assertThrows(PolicyEnforcementException.class, () ->
                enforcer.acceptIdempotentSecurityEvent("worker-1", "evt-stale", "IAM_SECURITY_EVENT", RevisionType.ASSIGNMENT, 10L, 7L, 1L));
    }

    @Test
    void webSocketBlocksBlacklistedTokensAndUnauthorizedTenantDestinations() {
        TokenBlacklistService blacklist = mock(TokenBlacklistService.class);
        TenantAuthorizationService tenantAuth = mock(TenantAuthorizationService.class);
        when(blacklistProvider.getIfAvailable()).thenReturn(blacklist);
        when(tenantAuthProvider.getIfAvailable()).thenReturn(tenantAuth);
        WebSocketAuthInterceptor interceptor = new WebSocketAuthInterceptor(
                jwtTokenProvider, userDetailsService, supportChatService, blacklistProvider, tenantAuthProvider);

        when(jwtTokenProvider.validateUserToken("revoked-jwt")).thenReturn(true);
        when(blacklist.isTokenBlacklisted("revoked-jwt")).thenReturn(true);
        StompHeaderAccessor connectHeaders = StompHeaderAccessor.create(StompCommand.CONNECT);
        connectHeaders.addNativeHeader("Authorization", "Bearer revoked-jwt");
        Message<?> connectMsg = MessageBuilder.createMessage(new byte[0], connectHeaders.getMessageHeaders());
        assertThrows(AuthenticationException.class, () -> interceptor.preSend(connectMsg, null));

        UserPrincipal principal = UserPrincipal.builder().id(7L).email("u@example.test").enabled(true).build();
        UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(principal, null, List.of());
        when(tenantAuth.isUserAuthorizedForTenant(7L, 99L)).thenReturn(false);

        StompHeaderAccessor subHeaders = StompHeaderAccessor.create(StompCommand.SUBSCRIBE);
        subHeaders.setDestination("/topic/company.99.events");
        subHeaders.setUser(auth);
        assertThrows(AccessDeniedException.class, () ->
                interceptor.preSend(MessageBuilder.createMessage(new byte[0], subHeaders.getMessageHeaders()), null));

        StompHeaderAccessor sendHeaders = StompHeaderAccessor.create(StompCommand.SEND);
        sendHeaders.setDestination("/app/company.99.chat");
        sendHeaders.setUser(auth);
        assertThrows(AccessDeniedException.class, () ->
                interceptor.preSend(MessageBuilder.createMessage(new byte[0], sendHeaders.getMessageHeaders()), null));
    }

    @Test
    void searchExportEnforcerMasksRestrictedFieldsAndOmitsSecretAndUnknownFields() {
        SearchAndExportAuthorizationEnforcer exportEnforcer = new SearchAndExportAuthorizationEnforcer(pep);
        Map<String, Object> row = Map.of(
                "displayName", "Jane Candidate",
                "email", "jane.candidate@example.com",
                "internalNotes", "CONFIDENTIAL_HIRING_MEMO",
                "unregisteredField", "LEAK_TEST");
        Map<String, Object> projected = exportEnforcer.projectAuthorizedExportFields(row, true, false, "corr-exp");
        assertEquals("Jane Candidate", projected.get("displayName"));
        assertNotEquals("jane.candidate@example.com", projected.get("email"));
        assertFalse(projected.containsKey("internalNotes"));
        assertFalse(projected.containsKey("unregisteredField"));
        assertTrue(exportEnforcer.projectAuthorizedExportFields(row, false, true, "corr-exp").isEmpty());
    }

    @Test
    void redisCacheIsolatesNamespacesTenantsAndFailsClosedOnOutage() {
        EnforcementCacheService cache = new EnforcementCacheService(cacheBackend);
        SecurityRevisions revs = new SecurityRevisions(1, 1, 1, 1, 1, 1, 1, 1, 1, 1, 1);
        String authKey = cache.buildDecisionKey(ExecutionMode.AUTHORITATIVE, 10L, 7L, null,
                "job_posting", "1", 1L, "publish", 1L, revs, "2.0.0", "1.0.0");
        String shadowKey = cache.buildDecisionKey(ExecutionMode.SHADOW, 10L, 7L, null,
                "job_posting", "1", 1L, "publish", 1L, revs, "2.0.0", "1.0.0");

        assertTrue(authKey.startsWith(EnforcementCacheService.NAMESPACE_DECISION));
        assertTrue(shadowKey.startsWith(EnforcementCacheService.NAMESPACE_SHADOW));
        assertThrows(IllegalArgumentException.class, () -> cache.cacheShadowDiagnostic(authKey, "pollute"));

        // Redis outage must never return a cached ALLOW.
        when(cacheBackend.isAvailable()).thenReturn(false);
        assertEquals(Optional.empty(), cache.getVerifiedAuthoritativeDecision(authKey, 10L, 7L, 1L, revs));
    }
}
