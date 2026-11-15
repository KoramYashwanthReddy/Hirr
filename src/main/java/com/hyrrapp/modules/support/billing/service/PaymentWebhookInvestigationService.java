package com.hyrrapp.modules.support.billing.service;

import com.hyrrapp.modules.auth.security.UserPrincipal;
import com.hyrrapp.modules.support.billing.dto.PaymentWebhookEventDto;

import java.util.List;

public interface PaymentWebhookInvestigationService {

    List<PaymentWebhookEventDto> getWebhooksForTransaction(Long transactionId, UserPrincipal principal);

    PaymentWebhookEventDto getWebhookDetail(Long eventId, UserPrincipal principal);
}

