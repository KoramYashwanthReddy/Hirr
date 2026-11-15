package com.hyrrapp.modules.support.chat.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ConvertChatToTicketRequest {

    private String priority;
    private Long categoryId;
    private Long subcategoryId;
    private String additionalNotes;
    private String clientIdempotencyKey;
}

