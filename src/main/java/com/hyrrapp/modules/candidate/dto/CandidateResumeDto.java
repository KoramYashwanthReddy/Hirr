package com.hyrrapp.modules.candidate.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class CandidateResumeDto {

    private Long id;
    private Long candidateId;
    private String originalFilename;
    private String category;
    private String mimeType;
    private Long fileSize;
    private String fileChecksum;
    private Boolean primary;
    private Integer version;
    private Boolean active;
    private String scanStatus;
    private Long parentDocumentId;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
    private String downloadUri;
    private String previewUri;
}
