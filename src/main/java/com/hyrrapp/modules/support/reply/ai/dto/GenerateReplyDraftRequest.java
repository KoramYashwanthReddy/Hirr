package com.hyrrapp.modules.support.reply.ai.dto;

import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class GenerateReplyDraftRequest {

    private String refinementType; // MAKE_SHORTER, MAKE_DETAILED, MORE_PROFESSIONAL, MORE_EMPATHETIC, SIMPLIFY_EXPLANATION, REQUEST_CLARIFICATION

    @Size(max = 500, message = "Custom instruction must not exceed 500 characters")
    private String customInstruction;

    private List<String> referenceArticleIds;

    @Builder.Default
    private boolean includeInternalNotes = false; // Internal notes used ONLY for understanding context, NEVER leaked
}

