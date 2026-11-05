package com.hyrrapp.notification.featureflag.dto;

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
public class EmergencyControlRequest {

    @NotBlank(message = "Reason for emergency control action is mandatory")
    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}

