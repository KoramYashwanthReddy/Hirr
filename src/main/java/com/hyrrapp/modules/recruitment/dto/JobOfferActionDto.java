package com.hyrrapp.modules.recruitment.dto;

import com.hyrrapp.modules.recruitment.enums.JobOfferActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobOfferActionDto {

    private Long id;
    private Long offerId;
    private JobOfferActionType actionType;
    private Long actorId;
    private String actorName;
    private String actorEmail;
    private String actorRole;
    private String previousStatus;
    private String newStatus;
    private String notes;
    private LocalDateTime createdAt;
}

