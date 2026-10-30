package com.hyrrapp.modules.recruitment.talentpool.dto;

import lombok.*;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TalentPoolActivityLogResponse {

    private Long id;
    private Long poolId;
    private Long actorUserId;
    private String actorName;
    private String activityType;
    private String details;
    private LocalDateTime createdAt;
}

