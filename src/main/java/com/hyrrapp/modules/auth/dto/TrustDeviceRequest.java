package com.hyrrapp.modules.auth.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TrustDeviceRequest {
    @NotBlank
    @Pattern(regexp = "TRUST|DONT_TRUST")
    private String trustChoice;

    @Min(1)
    @Max(30)
    private int rememberDays;
}
