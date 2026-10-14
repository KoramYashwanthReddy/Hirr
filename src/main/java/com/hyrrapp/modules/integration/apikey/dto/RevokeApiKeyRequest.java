package com.hyrrapp.modules.integration.apikey.dto;

import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RevokeApiKeyRequest {

    @Size(max = 500, message = "Reason must not exceed 500 characters")
    private String reason;
}
