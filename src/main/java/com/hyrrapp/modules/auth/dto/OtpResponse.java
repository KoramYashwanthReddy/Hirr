package com.hyrrapp.modules.auth.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OtpResponse {
    private String email;
    private boolean verified;
    private boolean sent;
    private String message;

    private String verificationToken;

    @JsonIgnore
    private String generatedCode;
}

