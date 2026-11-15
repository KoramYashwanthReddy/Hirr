package com.hyrrapp.modules.support.analytics.executive.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ExportDownloadDto {

    private String exportId;
    private String filename;
    private String contentType;
    private byte[] contentBytes;
    private long fileSizeBytes;
    private String sha256Hash;
}

