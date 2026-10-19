package com.hyrrapp.modules.calendar.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ValidateUrlResponse {

    private String url;

    private boolean safe;

    private String scheme;

    private String host;

    private String rejectionReason;
}
