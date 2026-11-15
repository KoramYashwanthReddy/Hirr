package com.hyrrapp.modules.support.technical.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompleteHandoffRequest {

    @NotBlank(message = "Action is required (ACCEPT or REJECT)")
    private String action; // ACCEPT, REJECT

    private String responseNotes;
}

