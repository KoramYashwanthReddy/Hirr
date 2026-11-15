package com.hyrrapp.modules.support.email.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InboundAttachmentDto {
    private String filename;
    private String contentType;
    private long sizeBytes;
    private String checksum;
    private String downloadUrl;
}

