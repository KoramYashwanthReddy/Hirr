package com.hyrrapp.messaging.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.messaging.dto.InMailQuotaResponse;
import com.hyrrapp.messaging.dto.InMailResponse;
import com.hyrrapp.messaging.dto.RespondInMailRequest;
import com.hyrrapp.messaging.dto.SendInMailRequest;
import com.hyrrapp.messaging.security.MessagingPrincipal;
import org.springframework.data.domain.Pageable;

public interface InMailService {

    InMailResponse sendInMail(MessagingPrincipal sender, SendInMailRequest request);

    InMailResponse respondToInMail(Long inmailId, MessagingPrincipal recipient, RespondInMailRequest request);

    InMailQuotaResponse getQuota(Long userId, Long companyId);

    PageResponse<InMailResponse> getSentInMails(Long senderId, Pageable pageable);

    PageResponse<InMailResponse> getReceivedInMails(Long recipientId, Pageable pageable);
}
