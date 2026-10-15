package com.hyrrapp.modules.email.service;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.dto.SendEmailRequest;
import com.hyrrapp.modules.email.entity.EmailStatus;
import org.springframework.data.domain.Pageable;

public interface EmailCommunicationService {

    EmailResponse sendEmail(SendEmailRequest request);

    PageResponse<EmailResponse> getEmails(String userEmail, Pageable pageable);

    PageResponse<EmailResponse> getEmailsByStatus(String userEmail, EmailStatus status, Pageable pageable);

    EmailResponse getEmailById(Long id, String userEmail);

    EmailResponse retryFailedEmail(Long id, String userEmail);

    int processQueuedEmails();
}
