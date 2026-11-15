package com.hyrrapp.modules.support.trustsafety.misconduct.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CreateReportInfoRequest {

    @NotBlank(message = "Question text is required")
    private String questionText;
}

