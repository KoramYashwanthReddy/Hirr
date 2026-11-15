package com.hyrrapp.common.secrets.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RetireSecretVersionRequest {

    @NotBlank(message = "secretKey must not be blank")
    private String secretKey;

    @NotNull(message = "versionNumber must not be null")
    private Integer versionNumber;

    private String reason;
}

