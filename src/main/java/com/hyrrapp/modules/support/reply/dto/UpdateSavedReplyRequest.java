package com.hyrrapp.modules.support.reply.dto;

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
public class UpdateSavedReplyRequest {

    @Size(min = 1, max = 150, message = "Template name must be between 1 and 150 characters")
    private String name;

    @Size(max = 255, message = "Description must not exceed 255 characters")
    private String description;

    private String category;

    @Size(min = 1, max = 5000, message = "Template body must be between 1 and 5000 characters")
    private String body;

    private String communicationContext; // 'CUSTOMER_REPLY', 'INTERNAL_NOTE', 'BOTH'
    private String visibilityScope;      // 'PERSONAL', 'TEAM', 'COMPANY', 'GLOBAL'
    private String teamId;
    private String companyId;
    private List<String> tags;
    private Long version;
}

