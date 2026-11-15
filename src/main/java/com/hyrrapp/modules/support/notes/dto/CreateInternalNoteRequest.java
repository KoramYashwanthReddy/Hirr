package com.hyrrapp.modules.support.notes.dto;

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
public class CreateInternalNoteRequest {

    @NotBlank(message = "Note content must not be blank")
    @Size(min = 1, max = 4000, message = "Note content must be between 1 and 4000 characters")
    private String content;

    private String noteType; // optional: 'NOTE' or 'DISCUSSION_REPLY'
}

