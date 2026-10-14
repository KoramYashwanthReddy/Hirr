package com.hyrrapp.modules.integration.apikey.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

import java.time.LocalDateTime;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RotateApiKeyRequest {

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;

    private LocalDateTime expiresAt;
}
