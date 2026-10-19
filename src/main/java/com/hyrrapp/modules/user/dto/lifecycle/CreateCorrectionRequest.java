package com.hyrrapp.modules.user.dto.lifecycle;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateCorrectionRequest {

    @NotBlank(message = "Field name is required")
    @Size(max = 100, message = "Field name cannot exceed 100 characters")
    private String fieldName;

    private String currentValue;

    @NotBlank(message = "Requested value is required")
    private String requestedValue;

    @Size(max = 500, message = "Reason cannot exceed 500 characters")
    private String reason;
}
