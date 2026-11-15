package com.hyrrapp.modules.support.omnichannel.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OmnichannelAttachmentInputDto {
    private String attachmentId;
    private String fileName;
    private String mimeType;
    private long sizeBytes;
    private String scanStatus; // CLEAN, INFECTED, UNSCANNED
}

