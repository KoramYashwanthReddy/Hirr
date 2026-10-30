package com.hyrrapp.modules.recruitment.talentpool.dto;

import com.hyrrapp.modules.recruitment.talentpool.entity.NoteVisibility;
import jakarta.validation.constraints.NotBlank;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RecruiterCandidateNoteRequest {

    @NotBlank(message = "Note content is required")
    private String noteContent;

    private NoteVisibility visibility;

    private Long poolId;
}

