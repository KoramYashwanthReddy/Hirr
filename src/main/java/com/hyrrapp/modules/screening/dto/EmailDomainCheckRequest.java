package com.hyrrapp.modules.screening.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class EmailDomainCheckRequest {

    @Size(max = 254, message = "Email address must not exceed 254 characters")
    private String email;

    @Size(max = 253, message = "Domain must not exceed 253 characters")
    private String domain;
}

