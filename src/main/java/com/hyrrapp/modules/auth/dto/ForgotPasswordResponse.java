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
public class ForgotPasswordResponse {

    private String message;

    /** Legacy source compatibility only; reset secrets are never serialized in the response. */
    @JsonIgnore
    private String email;
    @JsonIgnore
    private String resetToken;
    @JsonIgnore
    private String resetLink;
}
