package com.hyrrapp.modules.support.incident.communication.dto;

import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PublishRecoveryUpdateRequest {

    private String visibility;

    private String publicationNotes;
}

