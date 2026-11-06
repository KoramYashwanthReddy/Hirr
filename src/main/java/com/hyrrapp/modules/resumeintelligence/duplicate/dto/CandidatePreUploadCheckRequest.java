package com.hyrrapp.modules.resumeintelligence.duplicate.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CandidatePreUploadCheckRequest {
    private String fileChecksum;
    private String filename;
    private Long fileSize;
}

