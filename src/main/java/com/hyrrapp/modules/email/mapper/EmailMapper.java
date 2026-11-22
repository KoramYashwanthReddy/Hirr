package com.hyrrapp.modules.email.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.entity.EmailMessage;
import org.springframework.data.domain.Page;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

public final class EmailMapper {

    private EmailMapper() {
    }

    public static EmailResponse toResponse(EmailMessage emailMessage) {
        if (emailMessage == null) {
            return null;
        }

        return EmailResponse.builder()
                .id(emailMessage.getId())
                .emailType(emailMessage.getEmailType())
                .recipientEmail(emailMessage.getRecipientEmail())
                .recipientName(emailMessage.getRecipientName())
                .subject(emailMessage.getSubject())
                .templateCode(emailMessage.getTemplateCode())
                .status(emailMessage.getStatus())
                .providerMessageId(emailMessage.getProviderMessageId())
                .attemptCount(emailMessage.getAttemptCount())
                .lastAttemptAt(emailMessage.getLastAttemptAt())
                .sentAt(emailMessage.getSentAt())
                .failedAt(emailMessage.getFailedAt())
                .failureReason(emailMessage.getFailureReason())
                .relatedResourceType(emailMessage.getRelatedResourceType())
                .relatedResourceId(emailMessage.getRelatedResourceId())
                .idempotencyKey(emailMessage.getIdempotencyKey())
                .createdAt(emailMessage.getCreatedAt())
                .build();
    }

    public static List<EmailResponse> toResponseList(List<EmailMessage> emailMessages) {
        if (emailMessages == null || emailMessages.isEmpty()) {
            return Collections.emptyList();
        }

        return emailMessages.stream()
                .map(EmailMapper::toResponse)
                .collect(Collectors.toList());
    }

    public static PageResponse<EmailResponse> toPageResponse(Page<EmailMessage> page) {
        if (page == null) {
            return null;
        }

        List<EmailResponse> content = toResponseList(page.getContent());

        return PageResponse.<EmailResponse>builder()
                .content(content)
                .page(page.getNumber())
                .size(page.getSize())
                .totalElements(page.getTotalElements())
                .totalPages(page.getTotalPages())
                .first(page.isFirst())
                .last(page.isLast())
                .build();
    }
}
