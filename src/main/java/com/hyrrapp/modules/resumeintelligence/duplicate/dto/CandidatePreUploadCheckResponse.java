package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidatePreUploadCheckResponse {

    /**
     * True if the document exactly matches an active resume already owned by this candidate.
     */
    private boolean duplicateInOwnAccount;

    /**
     * Document ID of the candidate's existing active resume if duplicateInOwnAccount is true.
     */
    private Long existingDocumentId;

    /**
     * Existing document filename if duplicateInOwnAccount is true.
     */
    private String existingFilename;

    /**
     * Non-enumerating guidance message for the candidate.
     */
    private String message;

    /**
     * Recommended action for the candidate: PROCEED_NORMAL, REUSE_EXISTING, or UPLOAD_AS_NEW_VERSION.
     */
    private String suggestedAction;
}

