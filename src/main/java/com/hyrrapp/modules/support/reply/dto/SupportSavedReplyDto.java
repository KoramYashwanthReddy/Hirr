package com.hyrrapp.modules.support.reply.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SupportSavedReplyDto {
    private String templateId;
    private String name;
    private String description;
    private String category;
    private String body;
    private String communicationContext; // CUSTOMER_REPLY, INTERNAL_NOTE, BOTH
    private String visibilityScope;      // PERSONAL, TEAM, COMPANY, GLOBAL
    private String companyId;
    private String teamId;
    private Long creatorUserId;
    private String creatorName;
    private String creatorEmail;
    private String status;               // ACTIVE, ARCHIVED
    private Integer usageCount;
    private List<String> tags;
    private boolean favorite;
    private boolean canEdit;
    private boolean canArchive;
    private Instant createdAt;
    private Instant updatedAt;
    private Long version;
}

