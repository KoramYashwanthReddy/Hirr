package com.hyrrapp.applications.dto;

import com.hyrrapp.applications.model.ApplicationStatus;
import com.hyrrapp.applications.model.ApplicationStatusHistory;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ApplicationStatusHistoryDto {

    private Long id;
    private Long applicationId;
    private ApplicationStatus previousStatus;
    private ApplicationStatus newStatus;
    private Long changedByUserId;
    private String changedByEmail;
    private String actorRole;
    private String reason;
    private String notes;
    private Instant changedAt;

    public static ApplicationStatusHistoryDto fromEntity(ApplicationStatusHistory h) {
        if (h == null) return null;
        return ApplicationStatusHistoryDto.builder()
                .id(h.getId())
                .applicationId(h.getApplicationId())
                .previousStatus(h.getPreviousStatus())
                .newStatus(h.getNewStatus())
                .changedByUserId(h.getChangedByUserId())
                .changedByEmail(h.getChangedByEmail())
                .actorRole(h.getActorRole())
                .reason(h.getReason())
                .notes(h.getNotes())
                .changedAt(h.getChangedAt())
                .build();
    }
}
