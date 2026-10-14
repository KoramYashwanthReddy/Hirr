package com.hyrrapp.modules.featureflag.dto;

import com.hyrrapp.modules.featureflag.entity.RolloutUnit;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RolloutPreviewRequest {

    @NotBlank(message = "Subject ID is required (User ID or Company ID)")
    private String subjectId;

    private RolloutUnit rolloutUnit;
}
