package com.hyrrapp.modules.webhook.recovery;

import com.hyrrapp.common.exception.ResourceNotFoundException;
import com.hyrrapp.common.exception.BusinessException;
import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.superadmin.entity.WebhookConfig;
import com.hyrrapp.modules.superadmin.repository.WebhookConfigRepository;
import com.hyrrapp.modules.webhook.delivery.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.beans.factory.annotation.Value;
import java.time.LocalDateTime;
import java.util.List;

@Service @RequiredArgsConstructor
public class WebhookRecoveryServiceImpl implements WebhookRecoveryService {
    private final WebhookConfigRepository endpointRepository;
    private final WebhookDeliveryRepository deliveryRepository;
    private final WebhookDeadLetterRepository deadLetterRepository;
    private final WebhookRecoveryAuditRepository auditRepository;
    private final WebhookRecoveryAuditWriter auditWriter;
    @Value("${hyrrapp.webhooks.recovery.max-manual-replays:3}") private int maxManualReplays;

    @Override @Transactional(readOnly=true) public Page<WebhookRecoveryResponse> failed(UserPrincipal p, Long id, int page, int size) { owned(p,id); return deliveryRepository.findByEndpointIdAndStatusInOrderByCompletedAtDesc(id, List.of(WebhookDeliveryStatus.FAILED, WebhookDeliveryStatus.DEAD_LETTERED), pageable(page,size)).map(d -> response(p,d)); }
    @Override @Transactional(readOnly=true) public Page<WebhookRecoveryResponse> deadLetters(UserPrincipal p, Long id, int page, int size) { owned(p,id); return deadLetterRepository.findByOwnerUserIdAndEndpointIdOrderByDeadLetteredAtDesc(p.getId(),id,pageable(page,size)).map(d -> recoveryRecord(p,d)); }
    @Override @Transactional(readOnly=true) public WebhookRecoveryResponse details(UserPrincipal p, Long id, String deliveryId) { owned(p,id); WebhookDelivery d=deliveryRepository.findByDeliveryId(deliveryId).filter(x->x.getEndpointId().equals(id)).orElseThrow(()->new ResourceNotFoundException("Webhook delivery not found")); return response(p,d); }
    @Override @Transactional public WebhookRecoveryResponse replay(UserPrincipal p, Long id, String deliveryId) {
        owned(p,id); WebhookDelivery d=deliveryRepository.lockByDeliveryId(deliveryId).filter(x->x.getEndpointId().equals(id)).orElseThrow(()->new ResourceNotFoundException("Webhook delivery not found"));
        String ineligibleReason=eligibilityReason(p,d);
        if (ineligibleReason!=null) { auditRejected(p,id,deliveryId,"INELIGIBLE", ineligibleReason, d.getFailureCode()); throw new BusinessException(ineligibleReason); }
        if (d.getClaimUntil()!=null && d.getClaimUntil().isAfter(LocalDateTime.now())) { auditRejected(p,id,deliveryId,"LEASED", "Delivery is currently leased", d.getFailureCode()); throw new BusinessException("Delivery is currently leased"); }
        WebhookDeadLetter dl=deadLetterRepository.lockByDeliveryId(deliveryId).orElseThrow(()->new BusinessException("Dead-letter record is unavailable"));
        if (dl.getReplayCount() >= Math.max(0,maxManualReplays)) { auditRejected(p,id,deliveryId,"REPLAY_LIMIT", "Manual replay limit reached", d.getFailureCode()); throw new BusinessException("Manual replay limit reached"); }
        d.setStatus(WebhookDeliveryStatus.PENDING); d.setAttemptCount(0); d.setMaxAttempts(Math.max(1,d.getMaxAttempts())); d.setNextAttemptAt(LocalDateTime.now()); d.setClaimToken(null); d.setClaimUntil(null); d.setClaimedAt(null); d.setCompletedAt(null); d.setReplayCount((d.getReplayCount()==null?0:d.getReplayCount())+1); deliveryRepository.save(d);
        dl.setLastReplayedAt(LocalDateTime.now()); dl.setReplayCount((dl.getReplayCount()==null?0:dl.getReplayCount())+1); deadLetterRepository.save(dl);
        audit(p,id,deliveryId,"MANUAL_REPLAY_ACCEPTED","ACCEPTED","Queued for delivery",d.getFailureCode()); return response(p,d);
    }
    @Override @Transactional(readOnly=true) public Page<WebhookRecoveryAuditResponse> history(UserPrincipal p, Long id, int page, int size) { owned(p,id); return auditRepository.findByOwnerUserIdAndEndpointIdOrderByCreatedAtDesc(p.getId(),id,pageable(page,size)).map(WebhookRecoveryAuditResponse::from); }
    private WebhookConfig owned(UserPrincipal p,Long id){ if(p==null||p.getId()==null) throw new AccessDeniedException("Authentication is required"); return endpointRepository.findByIdAndOwnerUserId(id,p.getId()).orElseThrow(()->new ResourceNotFoundException("Webhook endpoint not found")); }
    private Pageable pageable(int p,int s){return PageRequest.of(Math.max(0,p),Math.min(Math.max(1,s),100));}
    private WebhookRecoveryResponse response(UserPrincipal p,WebhookDelivery d){String reason=eligibilityReason(p,d);return new WebhookRecoveryResponse(d.getDeliveryId(),d.getEndpointId(),d.getEventId(),d.getEventType(),d.getStatus().name(),d.getFailureCode(),d.getFailureMessage(),d.getLastHttpStatus(),d.getAttemptCount(),d.getMaxAttempts(),d.getLastFailureAt(),d.getStatus()==WebhookDeliveryStatus.DEAD_LETTERED?d.getCompletedAt():null,reason==null,reason);}
    private WebhookRecoveryResponse recoveryRecord(UserPrincipal p,WebhookDeadLetter d){WebhookDelivery delivery=deliveryRepository.findByDeliveryId(d.getDeliveryId()).orElse(null);String reason=delivery==null?"The original delivery is unavailable":eligibilityReason(p,delivery);return new WebhookRecoveryResponse(d.getDeliveryId(),d.getEndpointId(),d.getEventId(),d.getEventType(),WebhookDeliveryStatus.DEAD_LETTERED.name(),d.getFailureCode(),d.getFailureMessage(),d.getLastHttpStatus(),d.getAttemptCount(),null,d.getFirstFailedAt(),d.getDeadLetteredAt(),reason==null,reason);}
    private String eligibilityReason(UserPrincipal p,WebhookDelivery d){if(d.getStatus()!=WebhookDeliveryStatus.DEAD_LETTERED)return "Only dead-lettered deliveries can be replayed";WebhookConfig endpoint=endpointRepository.findByIdAndOwnerUserId(d.getEndpointId(),p.getId()).orElse(null);if(endpoint==null)return "Webhook endpoint is unavailable";if(!Boolean.TRUE.equals(endpoint.getActive())||!"ACTIVE".equals(endpoint.getStatus()))return "Activate the webhook endpoint before replaying";if(!java.util.Objects.equals(endpoint.getConfigVersion(),d.getEndpointConfigVersion()))return "Endpoint configuration changed; this delivery cannot be replayed";WebhookDeadLetter dl=deadLetterRepository.findByDeliveryIdAndOwnerUserId(d.getDeliveryId(),p.getId()).orElse(null);if(dl==null)return "Dead-letter record is unavailable";if(dl.getReplayCount()>=Math.max(0,maxManualReplays))return "Manual replay limit reached";return null;}
    private void audit(UserPrincipal p,Long id,String delivery,String action,String outcome,String detail,String code){auditRepository.save(WebhookRecoveryAudit.builder().ownerUserId(p.getId()).actorUserId(p.getId()).endpointId(id).deliveryId(delivery).action(action).outcome(outcome).detail(detail).failureCode(code).build());}
    private void auditRejected(UserPrincipal p,Long id,String delivery,String reason,String detail,String code){String outcome=detail.equals("Manual replay limit reached")?"REPLAY_LIMIT":reason;auditWriter.record(WebhookRecoveryAudit.builder().ownerUserId(p.getId()).actorUserId(p.getId()).endpointId(id).deliveryId(delivery).action("MANUAL_REPLAY_REJECTED").outcome(outcome).detail(detail).failureCode(code).build());}
}
