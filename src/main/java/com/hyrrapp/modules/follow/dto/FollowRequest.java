package com.hyrrapp.modules.follow.dto;

import com.hyrrapp.modules.follow.entity.TargetType;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class FollowRequest {

    @NotNull(message = "targetType is required")
    private TargetType targetType;

    @NotNull(message = "targetId is required")
    @Positive(message = "targetId must be a positive number")
    private Long targetId;

    @Positive(message = "actingAsCompanyId must be a positive number")
    private Long actingAsCompanyId;
}
