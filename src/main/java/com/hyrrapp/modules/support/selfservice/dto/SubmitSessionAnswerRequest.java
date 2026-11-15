package com.hyrrapp.modules.support.selfservice.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SubmitSessionAnswerRequest {

    @NotBlank(message = "Option key is required")
    @Size(max = 64, message = "Option key must not exceed 64 characters")
    private String optionKey;

    @Size(max = 1000, message = "Notes must not exceed 1000 characters")
    private String notes;
}

