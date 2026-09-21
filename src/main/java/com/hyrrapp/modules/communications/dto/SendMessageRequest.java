package com.hyrrapp.modules.communications.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SendMessageRequest {
    private String recipient;
    private String category;
    private String subject;
    private String body;
    private String priority;
    private String attachment;
}
