package com.hyrrapp.modules.webhook.delivery;

import com.hyrrapp.modules.integration.vault.crypto.VaultEncryptionService;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.recovery.*;
import com.hyrrapp.modules.webhook.security.WebhookDestinationValidator;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.PlatformTransactionManager;
import java.lang.reflect.Constructor;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Optional;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WebhookDeliveryRecoveryTest {
    @Test void failureSanitizerRedactsSecretsWithoutFailingOnShortenedMessages() {
        WebhookDeliveryServiceImpl service=new WebhookDeliveryServiceImpl(mock(WebhookDeliveryRepository.class),mock(WebhookConfigRepository.class),mock(VaultEncryptionService.class),new WebhookDestinationValidator(false),mock(WebhookDeadLetterRepository.class),mock(WebhookRecoveryAuditRepository.class),mock(PlatformTransactionManager.class));
        String safe=ReflectionTestUtils.invokeMethod(service,"safeMessage",new IllegalStateException("secret=TOPSECRET"));
        assertNotNull(safe); assertTrue(safe.contains("[redacted]")); assertFalse(safe.contains("TOPSECRET"));
    }
    @Test void exhaustedRetryIsDeadLetteredOnceAndCopiesOnlySafeFailureMetadata() throws Exception {
        WebhookDeliveryRepository deliveries=mock(WebhookDeliveryRepository.class); WebhookConfigRepository endpoints=mock(WebhookConfigRepository.class); WebhookDeadLetterRepository deadLetters=mock(WebhookDeadLetterRepository.class); WebhookRecoveryAuditRepository audits=mock(WebhookRecoveryAuditRepository.class);
        WebhookDeliveryServiceImpl service=new WebhookDeliveryServiceImpl(deliveries,endpoints,mock(VaultEncryptionService.class),new WebhookDestinationValidator(false),deadLetters,audits,mock(PlatformTransactionManager.class));
        WebhookDelivery row=WebhookDelivery.builder().deliveryId("stable-delivery-id").eventId("event-1").endpointId(4L).eventType("APPLICATION_CREATED").payload("sensitive payload").status(WebhookDeliveryStatus.DELIVERING).attemptCount(5).maxAttempts(5).claimToken("claim-token").replayCount(0).endpointConfigVersion(0).build();
        WebhookConfig endpoint=WebhookConfig.builder().id(4L).ownerUserId(21L).build();
        when(deliveries.lockByDeliveryId("stable-delivery-id")).thenReturn(Optional.of(row)); when(endpoints.findById(4L)).thenReturn(Optional.of(endpoint)); when(deadLetters.findByDeliveryIdAndOwnerUserId("stable-delivery-id",21L)).thenReturn(Optional.empty());

        finish(service,"stable-delivery-id","claim-token",4L,"{\"secret\":\"never-copy\"}","event-1","APPLICATION_CREATED",false,503,"HTTP_RETRYABLE","Remote endpoint returned a retryable HTTP status",true);

        assertEquals(WebhookDeliveryStatus.DEAD_LETTERED,row.getStatus()); assertNotNull(row.getLastFailureAt()); assertEquals("HTTP_RETRYABLE",row.getFailureCode());
        verify(deadLetters).save(argThat(d->d.getDeliveryId().equals("stable-delivery-id")&&d.getOwnerUserId().equals(21L)&&d.getLastHttpStatus()==503&&d.getFailureMessage().equals("Remote endpoint returned a retryable HTTP status")));
        verify(deadLetters,never()).save(argThat(d->d.getFailureMessage()!=null&&d.getFailureMessage().contains("never-copy")));
        verify(audits).save(argThat(a->a.getAction().equals("AUTOMATIC_DEAD_LETTER")&&a.getOwnerUserId().equals(21L)));
    }

    @Test void staleClaimCannotChangeDeliveryOrCreateRecoveryRecords() throws Exception {
        WebhookDeliveryRepository deliveries=mock(WebhookDeliveryRepository.class); WebhookDeadLetterRepository deadLetters=mock(WebhookDeadLetterRepository.class); WebhookRecoveryAuditRepository audits=mock(WebhookRecoveryAuditRepository.class);
        WebhookDeliveryServiceImpl service=new WebhookDeliveryServiceImpl(deliveries,mock(WebhookConfigRepository.class),mock(VaultEncryptionService.class),new WebhookDestinationValidator(false),deadLetters,audits,mock(PlatformTransactionManager.class));
        WebhookDelivery row=WebhookDelivery.builder().deliveryId("d").status(WebhookDeliveryStatus.DELIVERING).claimToken("new-token").attemptCount(5).maxAttempts(5).build(); when(deliveries.lockByDeliveryId("d")).thenReturn(Optional.of(row));
        finish(service,"d","stale-token",1L,"{}","e","TYPE",false,503,"HTTP_RETRYABLE","safe",true);
        assertEquals(WebhookDeliveryStatus.DELIVERING,row.getStatus()); verify(deliveries,never()).save(any()); verifyNoInteractions(deadLetters,audits);
    }

    @Test void repeatedExhaustionUpdatesOneDeadLetterAndPreservesItsOriginalTimestamp() throws Exception {
        WebhookDeliveryRepository deliveries=mock(WebhookDeliveryRepository.class); WebhookConfigRepository endpoints=mock(WebhookConfigRepository.class); WebhookDeadLetterRepository deadLetters=mock(WebhookDeadLetterRepository.class); WebhookRecoveryAuditRepository audits=mock(WebhookRecoveryAuditRepository.class);
        WebhookDeliveryServiceImpl service=new WebhookDeliveryServiceImpl(deliveries,endpoints,mock(VaultEncryptionService.class),new WebhookDestinationValidator(false),deadLetters,audits,mock(PlatformTransactionManager.class));
        LocalDateTime original=LocalDateTime.now().minusDays(1).truncatedTo(ChronoUnit.SECONDS);
        WebhookDelivery row=WebhookDelivery.builder().deliveryId("stable-delivery-id").eventId("event-1").endpointId(4L).eventType("APPLICATION_CREATED").payload("payload").status(WebhookDeliveryStatus.DELIVERING).attemptCount(5).maxAttempts(5).claimToken("claim-token").replayCount(1).endpointConfigVersion(0).build();
        WebhookDeadLetter record=WebhookDeadLetter.builder().deliveryId("stable-delivery-id").endpointId(4L).ownerUserId(21L).eventId("event-1").eventType("APPLICATION_CREATED").firstFailedAt(original).deadLetteredAt(original).attemptCount(5).replayCount(1).build();
        when(deliveries.lockByDeliveryId("stable-delivery-id")).thenReturn(Optional.of(row)); when(endpoints.findById(4L)).thenReturn(Optional.of(WebhookConfig.builder().id(4L).ownerUserId(21L).build())); when(deadLetters.findByDeliveryIdAndOwnerUserId("stable-delivery-id",21L)).thenReturn(Optional.of(record));
        finish(service,"stable-delivery-id","claim-token",4L,"payload","event-1","APPLICATION_CREATED",false,503,"HTTP_RETRYABLE","Still unavailable",true);
        verify(deadLetters).save(record); assertEquals(original,record.getFirstFailedAt()); assertEquals(original,record.getDeadLetteredAt()); assertEquals("Still unavailable",record.getFailureMessage()); verify(audits).save(any(WebhookRecoveryAudit.class));
    }

    @Test void exhaustedDeliveryWithoutAnOwnerCannotEnterDeadLetteredState() throws Exception {
        WebhookDeliveryRepository deliveries=mock(WebhookDeliveryRepository.class); WebhookConfigRepository endpoints=mock(WebhookConfigRepository.class); WebhookDeadLetterRepository deadLetters=mock(WebhookDeadLetterRepository.class); WebhookRecoveryAuditRepository audits=mock(WebhookRecoveryAuditRepository.class);
        WebhookDeliveryServiceImpl service=new WebhookDeliveryServiceImpl(deliveries,endpoints,mock(VaultEncryptionService.class),new WebhookDestinationValidator(false),deadLetters,audits,mock(PlatformTransactionManager.class));
        WebhookDelivery row=WebhookDelivery.builder().deliveryId("d-orphan").endpointId(8L).status(WebhookDeliveryStatus.DELIVERING).attemptCount(5).maxAttempts(5).claimToken("claim").build();
        when(deliveries.lockByDeliveryId("d-orphan")).thenReturn(Optional.of(row)); when(endpoints.findById(8L)).thenReturn(Optional.of(WebhookConfig.builder().id(8L).ownerUserId(null).build()));
        finish(service,"d-orphan","claim",8L,"payload","event","TYPE",false,503,"NETWORK_RETRYABLE","safe failure",true);
        assertEquals(WebhookDeliveryStatus.FAILED,row.getStatus()); assertEquals("RECOVERY_OWNER_UNAVAILABLE",row.getFailureCode()); verifyNoInteractions(deadLetters,audits);
    }

    private void finish(WebhookDeliveryServiceImpl service,String id,String token,Long endpoint,String payload,String event,String type,boolean success,Integer status,String code,String message,boolean retryable) throws Exception {
        Class<?> claimType=Class.forName(WebhookDeliveryServiceImpl.class.getName()+"$Claim"); Constructor<?> c=claimType.getDeclaredConstructors()[0]; c.setAccessible(true); Object claim=c.newInstance(id,token,endpoint,payload,event,type);
        ReflectionTestUtils.invokeMethod(service,"finishInTransaction",claim,success,status,code,message,retryable,0L);
    }
}
