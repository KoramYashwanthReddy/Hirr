package com.hyrrapp.modules.user.dto.analytics;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateRecommendationStatusRequest {

    @NotBlank(message = "Status is required (ADDRESSED or DISMISSED)")
    private String status;
}
