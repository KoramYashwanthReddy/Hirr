package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.CommunicationCategory;
import com.hyrrapp.modules.recruitment.enums.CommunicationChannel;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RecruitmentCommunicationTemplateDto {

    private Long id;
    private Long companyId;
    private String templateKey;
    private String templateName;
    private CommunicationCategory category;
    private CommunicationChannel channel;
    private String subjectTemplate;
    private String bodyTemplate;
    private String supportedVariables;
    private Integer version;
    private Boolean isActive;
    private Boolean isSystemDefault;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

