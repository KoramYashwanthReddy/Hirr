package com.hyrrapp.social.dto;

import com.hyrrapp.social.domain.ProfileType;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class BlockRequest {

    @NotNull(message = "Target ID is required")
    private Long targetId;

    @Builder.Default
    private ProfileType targetType = ProfileType.USER;

    private String reason;
}
