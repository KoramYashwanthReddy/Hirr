package com.hyrrapp.modules.support.reply.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateSavedReplyRequest {

    @NotBlank(message = "Template name is required")
    @Size(min = 1, max = 150, message = "Template name must be between 1 and 150 characters")
    private String name;

    @Size(max = 255, message = "Description must not exceed 255 characters")
    private String description;

    @Builder.Default
    private String category = "GENERAL";

    @NotBlank(message = "Template body is required")
    @Size(min = 1, max = 5000, message = "Template body must be between 1 and 5000 characters")
    private String body;

    @Builder.Default
    private String communicationContext = "CUSTOMER_REPLY"; // 'CUSTOMER_REPLY', 'INTERNAL_NOTE', 'BOTH'

    @Builder.Default
    private String visibilityScope = "COMPANY"; // 'PERSONAL', 'TEAM', 'COMPANY', 'GLOBAL'

    private String teamId;
    private String companyId;
    private List<String> tags;
}

