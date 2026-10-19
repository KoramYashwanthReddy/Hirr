package com.hyrrapp.modules.company.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CompanyMediaResponse {

    private Long id;
    private Long companyId;
    private String title;
    private String caption;
    private String mediaType;
    private String storageReference;
    private String url;
    private String mimeType;
    private Long fileSize;
    private Integer displayOrder;
    private Boolean isPublished;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
