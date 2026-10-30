package com.hyrrapp.modules.recruitment.fairhiring.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.recruitment.fairhiring.entity.FairHiringRevealEvent;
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
public class FairHiringRevealEventDto {

    private Long id;
    private Long applicationId;
    private Long companyId;
    private Long revealedByUserId;
    private String revealedByEmail;
    private String revealedAtStage;
    private String reason;
    private String revealedFields;
    private LocalDateTime revealedAt;

    public static FairHiringRevealEventDto fromEntity(FairHiringRevealEvent entity) {
        if (entity == null) {
            return null;
        }
        return FairHiringRevealEventDto.builder()
                .id(entity.getId())
                .applicationId(entity.getApplicationId())
                .companyId(entity.getCompanyId())
                .revealedByUserId(entity.getRevealedByUserId())
                .revealedByEmail(entity.getRevealedByEmail())
                .revealedAtStage(entity.getRevealedAtStage())
                .reason(entity.getReason())
                .revealedFields(entity.getRevealedFields())
                .revealedAt(entity.getRevealedAt())
                .build();
    }
}
