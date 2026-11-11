package com.hyrrapp.modules.fraudqueue.dto;

import com.hyrrapp.modules.fraudqueue.model.NoteType;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AddNoteRequest {

    @Builder.Default
    private NoteType noteType = NoteType.ANALYSIS;

    @NotBlank(message = "Note content is required")
    private String content;

    private String structuredFindingsJson;
}

