package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPoolResponse {

    private Long id;
    private Long companyId;
    private String name;
    private String description;
    private String category;
    private String sharingScope;
    private String status;
    private long memberCount;
    private Long createdByUserId;
    private String createdByName;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}

