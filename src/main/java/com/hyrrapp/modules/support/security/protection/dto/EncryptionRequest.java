package com.hyrrapp.modules.support.security.protection.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class EncryptionRequest {

    @NotBlank(message = "Plaintext cannot be blank")
    private String plaintext;

    private String aadContext; // e.g. SUPPORT_TICKET:TCK-1001:internal_note

    private String keyIdentifier; // Optional, defaults to active encryption key
}

