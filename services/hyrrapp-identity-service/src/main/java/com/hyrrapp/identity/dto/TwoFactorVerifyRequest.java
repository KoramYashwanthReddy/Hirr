package com.hyrrapp.identity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TwoFactorVerifyRequest {

    @NotBlank
    @Size(max = 128)
    private String tempToken;

    @NotBlank
    @Pattern(regexp = "^[0-9]{6}$", message = "Code must contain exactly six digits")
    private String code;
}
