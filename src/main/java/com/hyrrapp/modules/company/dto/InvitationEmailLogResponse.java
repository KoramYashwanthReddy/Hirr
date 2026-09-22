package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.email.entity.EmailStatus;
import com.hyrrapp.modules.email.entity.EmailType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InvitationEmailLogResponse {
    private Long id;
    private EmailType emailType;
    private String emailTypeFormatted;
    private String subject;
    private String recipientEmail;
    private EmailStatus status;
    private String errorMessage;
    private Integer retryCount;
    private LocalDateTime createdAt;
    private String createdAtFormatted;
    private LocalDateTime sentAt;
    private String sentAtFormatted;
}
