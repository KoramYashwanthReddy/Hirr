package com.hyrrapp.modules.support.security.protection.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class DecryptionRequest {

    @NotBlank(message = "Serialized envelope cannot be blank")
    private String serializedEnvelope;

    private String expectedAadContext;
}

