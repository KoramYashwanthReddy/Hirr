package com.hyrrapp.modules.support.reply.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SavedReplyPreviewResponse {
    private String templateId;
    private String templateName;
    private String rawBody;
    private String renderedBody;
    private String communicationContext;
    private String targetContext;
    private boolean contextCompatible;
    private List<String> resolvedPlaceholders;
    private List<String> unresolvedPlaceholders;
    private String ticketReference;
    private String requesterName;
}

