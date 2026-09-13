package com.hyrrapp.modules.email.mapper;

import com.hyrrapp.common.api.PageResponse;
import com.hyrrapp.modules.email.dto.EmailResponse;
import com.hyrrapp.modules.email.entity.EmailMessage;
import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class EmailMapperTest {

    @Test
    @DisplayName("EmailMapper: should map EmailMessage entity to EmailResponse DTO")
    void testToResponse() {
        LocalDateTime now = LocalDateTime.now();
        EmailMessage message = EmailMessage.builder()
                .id(1L)
                .emailType(EmailType.APPLICATION_CREATED)
                .recipientEmail("user@example.com")
                .recipientName("Alice")
                .subject("Application Created")
                .templateCode("application_created")
                .renderedBody("<html>Test</html>")
                .status(EmailStatus.SENT)
                .providerMessageId("msg-12345")
                .attemptCount(1)
                .lastAttemptAt(now)
                .sentAt(now)
                .failedAt(null)
                .failureReason(null)
                .relatedResourceType("APPLICATION")
                .relatedResourceId(10L)
                .createdAt(now)
                .build();

        EmailResponse response = EmailMapper.toResponse(message);

        assertThat(response).isNotNull();
        assertThat(response.getId()).isEqualTo(1L);
        assertThat(response.getEmailType()).isEqualTo(EmailType.APPLICATION_CREATED);
        assertThat(response.getRecipientEmail()).isEqualTo("user@example.com");
        assertThat(response.getRecipientName()).isEqualTo("Alice");
        assertThat(response.getSubject()).isEqualTo("Application Created");
        assertThat(response.getStatus()).isEqualTo(EmailStatus.SENT);
        assertThat(response.getProviderMessageId()).isEqualTo("msg-12345");
        assertThat(response.getAttemptCount()).isEqualTo(1);
        assertThat(response.getSentAt()).isEqualTo(now);
    }

    @Test
    @DisplayName("EmailMapper: should return null when mapping null entity")
    void testToResponseNull() {
        assertThat(EmailMapper.toResponse(null)).isNull();
    }

    @Test
    @DisplayName("EmailMapper: should map list of email messages")
    void testToResponseList() {
        EmailMessage message = EmailMessage.builder()
                .id(1L)
                .emailType(EmailType.WELCOME)
                .recipientEmail("test@example.com")
                .subject("Welcome")
                .status(EmailStatus.SENT)
                .build();

        List<EmailResponse> list = EmailMapper.toResponseList(List.of(message));
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getSubject()).isEqualTo("Welcome");

        assertThat(EmailMapper.toResponseList(null)).isEmpty();
        assertThat(EmailMapper.toResponseList(Collections.emptyList())).isEmpty();
    }

    @Test
    @DisplayName("EmailMapper: should map Page to PageResponse")
    void testToPageResponse() {
        EmailMessage message = EmailMessage.builder()
                .id(1L)
                .emailType(EmailType.INTERVIEW_CREATED)
                .recipientEmail("user@example.com")
                .subject("Interview")
                .status(EmailStatus.QUEUED)
                .build();

        Page<EmailMessage> page = new PageImpl<>(List.of(message), PageRequest.of(0, 10), 1);
        PageResponse<EmailResponse> pageResponse = EmailMapper.toPageResponse(page);

        assertThat(pageResponse).isNotNull();
        assertThat(pageResponse.getContent()).hasSize(1);
        assertThat(pageResponse.getPage()).isEqualTo(0);
        assertThat(pageResponse.getSize()).isEqualTo(10);
        assertThat(pageResponse.getTotalElements()).isEqualTo(1L);
        assertThat(pageResponse.getTotalPages()).isEqualTo(1);
        assertThat(pageResponse.isFirst()).isTrue();
        assertThat(pageResponse.isLast()).isTrue();

        assertThat(EmailMapper.toPageResponse(null)).isNull();
    }
}
