package com.hyrrapp.modules.company.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PublishWorkflowVersionRequest {
    private String changeSummary;
    private boolean makeActive;
}
