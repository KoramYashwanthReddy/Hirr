package com.hyrrapp.modules.support.privacy.dto;

import lombok.*;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ProcessPrivacyRequest {

    private String executionNote;
    private Boolean dryRun;
}

