package com.hyrrapp.modules.webhook.recovery;

import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.util.ReflectionTestUtils;
import java.time.LocalDateTime;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WebhookRecoveryServiceTest {
    private WebhookConfigRepository endpoints;
    private WebhookDeliveryRepository deliveries;
    private WebhookDeadLetterRepository deadLetters;
    private WebhookRecoveryAuditRepository audits;
    private WebhookRecoveryAuditWriter auditWriter;
    private WebhookRecoveryServiceImpl service;
    private final UserPrincipal owner = UserPrincipal.builder().id(17L).build();

    @BeforeEach void setUp() {
        endpoints=mock(WebhookConfigRepository.class); deliveries=mock(WebhookDeliveryRepository.class); deadLetters=mock(WebhookDeadLetterRepository.class); audits=mock(WebhookRecoveryAuditRepository.class); auditWriter=mock(WebhookRecoveryAuditWriter.class);
        service=new WebhookRecoveryServiceImpl(endpoints,deliveries,deadLetters,audits,auditWriter);
        ReflectionTestUtils.setField(service,"maxManualReplays",3);
        when(endpoints.findByIdAndOwnerUserId(9L,17L)).thenReturn(Optional.of(WebhookConfig.builder().id(9L).ownerUserId(17L).status("ACTIVE").active(true).configVersion(2).build()));
    }

    @Test void replayQueuesTheSameDeliveryAndRecordsOwnerAudit() {
        WebhookDelivery delivery=delivery(WebhookDeliveryStatus.DEAD_LETTERED,0);
        WebhookDeadLetter dead=deadLetter(0);
        when(deliveries.lockByDeliveryId("dl-1")).thenReturn(Optional.of(delivery)); when(deadLetters.findByDeliveryIdAndOwnerUserId("dl-1",17L)).thenReturn(Optional.of(dead)); when(deadLetters.lockByDeliveryId("dl-1")).thenReturn(Optional.of(dead));

        WebhookRecoveryResponse result=service.replay(owner,9L,"dl-1");

        assertEquals("dl-1",result.deliveryId()); assertEquals("PENDING",result.status()); assertEquals(1,delivery.getReplayCount()); assertEquals(0,delivery.getAttemptCount()); assertTrue(delivery.getNextAttemptAt().isBefore(LocalDateTime.now().plusSeconds(1)));
        assertEquals(1,dead.getReplayCount()); assertNotNull(dead.getLastReplayedAt()); verify(deliveries).save(delivery); verify(deadLetters).save(dead);
        verify(audits).save(argThat(a->a.getOwnerUserId().equals(17L)&&a.getActorUserId().equals(17L)&&a.getAction().equals("MANUAL_REPLAY_ACCEPTED")));
    }

    @Test void replayRejectsIneligibleStateAndAuditsOutsideTheRolledBackRequest() {
        when(deliveries.lockByDeliveryId("dl-1")).thenReturn(Optional.of(delivery(WebhookDeliveryStatus.DELIVERING,0)));
        assertThrows(BusinessException.class,()->service.replay(owner,9L,"dl-1"));
        verify(auditWriter).record(argThat(a->a.getOutcome().equals("INELIGIBLE")&&a.getOwnerUserId().equals(17L)));
        verify(deliveries,never()).save(any());
    }

    @Test void replayRejectsWhenLeaseIsStillActive() {
        WebhookDelivery d=delivery(WebhookDeliveryStatus.DEAD_LETTERED,0); d.setClaimUntil(LocalDateTime.now().plusMinutes(1)); when(deliveries.lockByDeliveryId("dl-1")).thenReturn(Optional.of(d)); when(deadLetters.findByDeliveryIdAndOwnerUserId("dl-1",17L)).thenReturn(Optional.of(deadLetter(0)));
        assertThrows(BusinessException.class,()->service.replay(owner,9L,"dl-1")); verify(auditWriter).record(argThat(a->a.getOutcome().equals("LEASED"))); verify(deadLetters,never()).lockByDeliveryId(anyString());
    }

    @Test void replayLimitPreventsAccidentalRepeatAndIsAudited() {
        when(deliveries.lockByDeliveryId("dl-1")).thenReturn(Optional.of(delivery(WebhookDeliveryStatus.DEAD_LETTERED,0))); when(deadLetters.findByDeliveryIdAndOwnerUserId("dl-1",17L)).thenReturn(Optional.of(deadLetter(3)));
        assertThrows(BusinessException.class,()->service.replay(owner,9L,"dl-1")); verify(auditWriter).record(argThat(a->a.getOutcome().equals("REPLAY_LIMIT"))); verify(deliveries,never()).save(any());
    }

    @Test void crossOwnerLookupDoesNotReachDeliveryAndMissingEndpointIsNotFound() {
        assertThrows(ResourceNotFoundException.class,()->service.details(owner,10L,"dl-1")); verifyNoInteractions(deliveries);
        assertThrows(AccessDeniedException.class,()->service.history(null,9L,0,20)); verifyNoInteractions(audits);
    }

    @Test void replayOfUnknownDeliveryUsesNotFound() {
        when(deliveries.lockByDeliveryId("missing")).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.replay(owner,9L,"missing"));
    }

    @Test void unauthenticatedAndCrossOwnerReplayNeverReadOrMutateDelivery() {
        assertThrows(AccessDeniedException.class,()->service.replay(null,9L,"dl-1"));
        when(endpoints.findByIdAndOwnerUserId(10L,17L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class,()->service.replay(owner,10L,"dl-1"));
        verifyNoInteractions(deliveries,deadLetters,audits,auditWriter);
    }

    @Test void endpointMustRemainActiveAndUnchangedForReplay() {
        WebhookDelivery d=delivery(WebhookDeliveryStatus.DEAD_LETTERED,0); when(deliveries.lockByDeliveryId("dl-1")).thenReturn(Optional.of(d));
        when(endpoints.findByIdAndOwnerUserId(9L,17L)).thenReturn(Optional.of(WebhookConfig.builder().id(9L).ownerUserId(17L).status("DISABLED").active(false).configVersion(2).build()));
        BusinessException error=assertThrows(BusinessException.class,()->service.replay(owner,9L,"dl-1"));
        assertEquals("Activate the webhook endpoint before replaying",error.getMessage()); verify(auditWriter).record(argThat(a->a.getDetail().contains("Activate"))); verify(deliveries,never()).save(any());
    }

    @Test void acceptingReplayAgainIsRejectedAndAuditedWithoutSecondMutation() {
        WebhookDelivery d=delivery(WebhookDeliveryStatus.PENDING,1); when(deliveries.lockByDeliveryId("dl-1")).thenReturn(Optional.of(d));
        assertThrows(BusinessException.class,()->service.replay(owner,9L,"dl-1"));
        verify(auditWriter).record(argThat(a->a.getOutcome().equals("INELIGIBLE"))); verify(deliveries,never()).save(any());
    }

    private WebhookDelivery delivery(WebhookDeliveryStatus status,int replayCount){return WebhookDelivery.builder().id(3L).deliveryId("dl-1").eventId("ev-1").eventType("APPLICATION_CREATED").endpointId(9L).payload("{\"ok\":true}").status(status).attemptCount(5).maxAttempts(5).replayCount(replayCount).nextAttemptAt(LocalDateTime.now()).claimUntil(null).failureCode("NETWORK_RETRYABLE").failureMessage("Connection failed").endpointConfigVersion(2).build();}
    private WebhookDeadLetter deadLetter(int replayCount){return WebhookDeadLetter.builder().deliveryId("dl-1").endpointId(9L).ownerUserId(17L).eventId("ev-1").eventType("APPLICATION_CREATED").failureCode("NETWORK_RETRYABLE").failureMessage("Connection failed").attemptCount(5).replayCount(replayCount).build();}
}
