package com.hyrrapp.common.operations.dto;

import com.hyrrapp.common.operations.entity.OpsChecklistItemEntity;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OpsChecklistItemDto {
    private String itemId;
    private String category;
    private String title;
    private String description;
    private String verificationMethod;
    private boolean required;
    private boolean blocking;
    private String integratedModule;
    private String status;
    private Instant createdAt;

    public static OpsChecklistItemDto fromEntity(OpsChecklistItemEntity entity) {
        if (entity == null) return null;
        return OpsChecklistItemDto.builder()
                .itemId(entity.getItemId())
                .category(entity.getCategory())
                .title(entity.getTitle())
                .description(entity.getDescription())
                .verificationMethod(entity.getVerificationMethod())
                .required(entity.isRequired())
                .blocking(entity.isBlocking())
                .integratedModule(entity.getIntegratedModule())
                .status(entity.getStatus())
                .createdAt(entity.getCreatedAt())
                .build();
    }
}

