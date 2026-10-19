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
public class BrandingAssetUploadResponse {

    private String assetType;
    private String url;
    private String storageReference;
    private String originalFilename;
    private String mimeType;
    private Long fileSize;
    private LocalDateTime uploadedAt;
}
