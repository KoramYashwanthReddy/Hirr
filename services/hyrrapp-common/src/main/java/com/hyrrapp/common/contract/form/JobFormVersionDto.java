package com.hyrrapp.common.contract.form;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Immutable published or draft version of a Dynamic Job Form.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true)
@JsonInclude(JsonInclude.Include.NON_NULL)
public class JobFormVersionDto {

    private Long id;
    private Long formId;
    private Long jobId;
    private Integer versionNumber;
    private JobFormVersionStatus status;
    private Instant publishedAt;
    private Long publishedByUserId;

    @Builder.Default
    private List<JobFormFieldDto> fields = new ArrayList<>();
}
