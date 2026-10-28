package com.hyrrapp.modules.interviewer.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewNoteRequest {

    @NotBlank(message = "Note text cannot be blank")
    private String text;

    @Builder.Default
    private Boolean isPrivate = true;
}
