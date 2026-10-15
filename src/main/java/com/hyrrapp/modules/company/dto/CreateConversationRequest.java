package com.hyrrapp.modules.company.dto;

import com.hyrrapp.modules.company.entity.VerificationStageType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateConversationRequest {

    private Long caseId;

    private VerificationStageType stageType;

    private Long correctionRequestId;

    private Long supportTicketId;

    private String supportTicketNumber;

    @NotBlank(message = "Topic is required")
    @Size(min = 3, max = 255, message = "Topic must be between 3 and 255 characters")
    private String topic;

    @NotBlank(message = "Initial message content is required")
    @Size(min = 1, max = 4000, message = "Message content must not exceed 4000 characters")
    private String initialMessage;

    private Long attachmentDocumentId;

    @Builder.Default
    private String messageType = "MESSAGE";
}
