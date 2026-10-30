package com.hyrrapp.modules.recruitment.fairhiring.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringAuditLog;
import com.hyrrapp.modules.recruitment.fairhiring.enums.FairHiringActionType;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FairHiringAuditLogDto {

    private Long id;
    private Long companyId;
    private Long jobId;
    private Long applicationId;
    private Long actorUserId;
    private String actorEmail;
    private FairHiringActionType actionType;
    private String details;
    private LocalDateTime createdAt;

    public static FairHiringAuditLogDto fromEntity(FairHiringAuditLog entity) {
        if (entity == null) {
            return null;
        }
        return FairHiringAuditLogDto.builder()
                .id(entity.getId())
                .companyId(entity.getCompanyId())
                .jobId(entity.getJobId())
                .applicationId(entity.getApplicationId())
                .actorUserId(entity.getActorUserId())
                .actorEmail(entity.getActorEmail())
                .actionType(entity.getActionType())
                .details(entity.getDetails())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}
