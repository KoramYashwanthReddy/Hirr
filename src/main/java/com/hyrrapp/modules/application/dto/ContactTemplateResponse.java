package com.hyrrapp.modules.application.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ContactTemplateResponse {
    private String id;
    private String name;
    private String defaultSubject;
    private String defaultBodyTemplate;
}
