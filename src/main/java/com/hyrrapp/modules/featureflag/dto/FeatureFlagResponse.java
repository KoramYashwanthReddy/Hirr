package com.hyrrapp.modules.featureflag.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.hyrrapp.modules.featureflag.entity.FeatureFlag;
import com.hyrrapp.modules.featureflag.entity.FeatureFlagStatus;
import lombok.*;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class FeatureFlagResponse {

    private static final DateTimeFormatter DISPLAY_FORMATTER = DateTimeFormatter.ofPattern("dd/MM/yyyy, hh:mm a");

    private Long id;
    private String name;
    private String flagKey;
    private String description;
    private String desc;
    private String category;
    private String owner;
    private boolean enabled;
    private String status;
    private FeatureFlagStatus lifecycleStatus;
    private Long version;
    private String environment;
    private String env;
    private String targetingScope;
    private String scope;
    private Integer rolloutPercentage;
    private Integer rollout;
    private String tags;
    private String moduleName;
    private String module;
    private String createdBy;
    private String updatedBy;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private LocalDateTime archivedAt;
    private String created;
    private String formattedUpdatedAt;

    public static FeatureFlagResponse fromEntity(FeatureFlag flag) {
        if (flag == null) return null;

        String formattedCreated = flag.getCreatedAt() != null ? flag.getCreatedAt().format(DISPLAY_FORMATTER) : null;
        String formattedUpdated = flag.getUpdatedAt() != null ? flag.getUpdatedAt().format(DISPLAY_FORMATTER) : null;

        String statusDisplay = switch (flag.getStatus()) {
            case ACTIVE -> "Enabled";
            case DISABLED -> "Disabled";
            case ARCHIVED -> "Archived";
        };

        return FeatureFlagResponse.builder()
                .id(flag.getId())
                .name(flag.getName())
                .flagKey(flag.getFlagKey())
                .description(flag.getDescription())
                .desc(flag.getDescription())
                .category(flag.getCategory())
                .owner(flag.getOwner() != null ? flag.getOwner() : (flag.getUpdatedBy() != null ? flag.getUpdatedBy() : "System Admin"))
                .enabled(flag.isEnabled())
                .status(statusDisplay)
                .lifecycleStatus(flag.getStatus())
                .version(flag.getVersion())
                .environment(flag.getEnvironment())
                .env(flag.getEnvironment())
                .targetingScope(flag.getTargetingScope())
                .scope(flag.getTargetingScope())
                .rolloutPercentage(flag.getRolloutPercentage())
                .rollout(flag.getRolloutPercentage())
                .tags(flag.getTags())
                .moduleName(flag.getModuleName())
                .module(flag.getModuleName())
                .createdBy(flag.getCreatedBy() != null ? flag.getCreatedBy() : "System Admin")
                .updatedBy(flag.getUpdatedBy() != null ? flag.getUpdatedBy() : "System Admin")
                .createdAt(flag.getCreatedAt())
                .updatedAt(flag.getUpdatedAt())
                .archivedAt(flag.getArchivedAt())
                .created(formattedCreated)
                .formattedUpdatedAt(formattedUpdated)
                .build();
    }
}
