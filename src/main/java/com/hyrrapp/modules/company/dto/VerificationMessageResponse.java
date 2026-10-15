package com.hyrrapp.modules.company.dto;

import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class VerificationMessageResponse {

    private Long id;
    private Long conversationId;
    private String senderRole;
    private String senderDisplayName;
    private String messageType;
    private String content;
    private Boolean isInternalOnly;
    private String status;
    private Long attachmentDocumentId;
    private String attachmentFileName;
    private String attachmentDocumentType;
    private Boolean isMine;
    private LocalDateTime createdAt;
}
