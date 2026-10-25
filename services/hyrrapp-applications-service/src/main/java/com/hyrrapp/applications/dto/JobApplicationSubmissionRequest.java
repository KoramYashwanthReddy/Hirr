package com.hyrrapp.applications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class JobApplicationSubmissionRequest {
    private Long resumeDocumentId;
    private Long formVersionId;
    private Map<String, Object> formAnswers;
    private String notes;
    private String coverLetter;
}
