package com.hyrrapp.modules.resumeintelligence.alignment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serializable;

/**
 * Module 22: Request payload for analyzing resume-to-job requirement alignment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeJobAlignmentRequest implements Serializable {

    private static final long serialVersionUID = 1L;

    /**
     * Target job posting identifier to analyze against.
     */
    private Long jobId;

    /**
     * Optional specific resume document identifier.
     * If null, analyzes candidate's confirmed profile data (or primary resume).
     */
    private Long documentId;

    /**
     * Optional target candidate ID for authorized recruiter callers.
     */
    private Long candidateId;
}

