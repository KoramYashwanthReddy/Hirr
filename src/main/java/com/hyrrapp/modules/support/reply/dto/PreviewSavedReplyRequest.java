package com.hyrrapp.modules.support.reply.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PreviewSavedReplyRequest {
    private String ticketReference;
    private String companyScope;
    private String targetContext; // 'CUSTOMER_REPLY' or 'INTERNAL_NOTE'
}

