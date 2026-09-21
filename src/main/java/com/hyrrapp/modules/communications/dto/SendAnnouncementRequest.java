package com.hyrrapp.modules.communications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendAnnouncementRequest {
    private String audience;
    private String type;
    private String title;
    private String body;
    private Boolean bannerChannel;
    private Boolean emailChannel;
    private Boolean pushChannel;
}
