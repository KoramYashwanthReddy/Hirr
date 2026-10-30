package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import jakarta.validation.constraints.NotNull;
import lombok.*;

import java.util.Map;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class SendRecruitmentCommunicationRequest {

    private Long applicationId;

    private Long candidateId;

    @NotNull(message = "Communication category is required")
    private CommunicationCategory category;

    @Builder.Default
    private CommunicationChannel channel = CommunicationChannel.BOTH;

    private String templateKey;

    private String customSubject;

    private String customMessage;

    private Map<String, Object> templateVariables;

    private Long relatedInterviewId;

    private Long relatedOfferId;

    private Long relatedPreHireCaseId;

    @Builder.Default
    private Boolean isConfidential = false;

    private String idempotencyKey;
}

