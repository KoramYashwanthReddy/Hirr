package com.hyrrapp.modules.recruitment.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RejectDocumentRequest {

    @NotBlank(message = "Rejection reason is mandatory")
    private String reason;
}

