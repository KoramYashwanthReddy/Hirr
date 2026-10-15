package com.hyrrapp.modules.company.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CorrectionResponseRequest {

    @NotBlank(message = "Response message is required")
    @Size(max = 2000, message = "Response message cannot exceed 2000 characters")
    private String response;
}
